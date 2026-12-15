package de.energieportal;

import de.energieportal.catalog.*;
import de.energieportal.commissions.CommissionService;
import de.energieportal.communication.CommunicationService;
import de.energieportal.distribution.Distribution;
import de.energieportal.distribution.DistributionService;
import de.energieportal.distribution.IntegrationsTyp;
import de.energieportal.identity.CurrentUser;
import de.energieportal.identity.IdentityService;
import de.energieportal.identity.Role;
import de.energieportal.ordering.Enums.OrderStatus;
import de.energieportal.ordering.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static de.energieportal.DeclarationsAndSecurityIntegrationTest.waitFor;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PilotIntegrationTest {
    static final String PW = "Test-Zugang-4711";
    @Autowired IdentityService identity;
    @Autowired DistributionService distributions;
    @Autowired TariffService tariffs;
    @Autowired OrderService orders;
    @Autowired CommissionService commissions;
    @Autowired CommunicationService communication;
    @Autowired JdbcClient jdbc;
    @Autowired MockMvc mvc;

    CurrentUser admin, vertrieb, vertrieb2;
    Tariff tariff;
    Distribution dist;

    @BeforeEach
    void setUp() throws Exception {
        TestDb.reset(jdbc);
        admin = identity.register("a1@test.de", PW, "A", "Eins", Set.of(Role.ADMIN));
        CurrentUser admin2 = identity.register("a2@test.de", PW, "A", "Zwei", Set.of(Role.ADMIN));
        vertrieb = identity.register("v1@test.de", PW, "Vera", "Vertrieb", Set.of(Role.VERTRIEB));
        vertrieb2 = identity.register("v2@test.de", PW, "Volker", "Verkauf", Set.of(Role.VERTRIEB));
        dist = distributions.create("POWERCOWNT", IntegrationsTyp.ASSISTIERT_MANUELL, null, null);
        Tariff t = tariffs.createDraft(new TariffData(dist.getId(), Kundengruppe.PRIVAT, Sparte.STROM, "Test Strom",
                "L GmbH", "Str. 1, 12345 Ort", "AG Ort", "HRB 1", "Tel", new BigDecimal("30"), new BigDecimal("10"), 12,
                "v", "k", "g", "p", null, "LASTSCHRIFT,UEBERWEISUNG", "h", "s", "w", false, "", "AGB1",
                LocalDate.now().minusDays(1), null), admin.id());
        tariff = tariffs.release(t.getId(), admin2.id());
    }

    String draftJson(String email) {
        return """
                {"tariffId":"%s","jahresverbrauchKwh":3000,"anrede":"Herr","vorname":"Karl","nachname":"Kunde","geburtsdatum":"1970-01-01",
                 "plz":"47623","ort":"Kevelaer","strasse":"Markt","hausnummer":"3","email":"%s","zahlungsart":"LASTSCHRIFT",
                 "kontoinhaber":"Karl Kunde","iban":"DE89370400440532013000","wechselart":"LIEFERANTENWECHSEL",
                 "wunschtermin":"%s","vorversorger":"Stadtwerke","zaehlernummer":"Z1"}""".formatted(tariff.getId(), email, LocalDate.now().plusMonths(1));
    }

    @Test
    void vertriebErfasstAuftragKundeUnterschreibtOfflineUndErhaeltEinladung() throws Exception {
        String res = mvc.perform(post("/api/vertrieb/auftraege").with(csrf()).with(as(vertrieb)).contentType("application/json")
                        .content(draftJson("karl@example.org")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = res.replaceAll(".*\"id\":\"([0-9a-f-]+)\".*", "$1");

        mvc.perform(get("/api/vertrieb/auftraege/" + id + "/formular").with(as(vertrieb)))
                .andExpect(status().isOk()).andExpect(content().contentType("application/pdf"));
        // Fremder Vertriebler sieht den Auftrag nicht
        mvc.perform(get("/api/vertrieb/auftraege/" + id).with(as(vertrieb2))).andExpect(status().isNotFound());

        // Pflichtkreuze fehlen (Kündigungsvollmacht, SEPA) → abgewiesen
        mvc.perform(multipart("/api/vertrieb/auftraege/" + id + "/offline").file(scan()).with(csrf()).with(as(vertrieb))
                        .param("unterschriftName", "Karl Kunde").param("unterschriebenAm", LocalDate.now().toString())
                        .param("einwilligungen", "AGB", "DATENSCHUTZ", "WIDERRUFSBELEHRUNG"))
                .andExpect(status().isUnprocessableContent());
        assertThat(jdbc.sql("SELECT count(*) FROM documents.dokument").query(Integer.class).single()).isZero(); // Rollback

        mvc.perform(multipart("/api/vertrieb/auftraege/" + id + "/offline").file(scan()).with(csrf()).with(as(vertrieb))
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .param("unterschriftName", "Karl Kunde").param("unterschriebenAm", LocalDate.now().toString())
                        .param("einwilligungen", "AGB", "DATENSCHUTZ", "WIDERRUFSBELEHRUNG", "KUENDIGUNGSVOLLMACHT", "SEPA_MANDAT"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("EINGEREICHT"))
                .andExpect(jsonPath("$.signaturweg").value("OFFLINE")).andExpect(jsonPath("$.erfasstDurchVertrieb").value(true));
        assertThat(jdbc.sql("SELECT count(*) FROM ordering.consent WHERE nachweis='PAPIER'").query(Integer.class).single()).isPositive();

        // Kunde bekommt Bestätigung (PDF) und Einladung; mit dem Einladungslink Passwort setzen und anmelden
        var kunde = identity.findByEmail("karl@example.org").orElseThrow();
        waitFor(() -> communication.forBezug("Auftrag:" + id).stream().findFirst());
        String invite = communication.forBezug("Konto:" + kunde.id()).getFirst().getText();
        Matcher m = Pattern.compile("token=([\\w-]{40,})").matcher(invite);
        assertThat(m.find()).isTrue();
        mvc.perform(post("/api/auth/password-reset").with(csrf()).contentType("application/json")
                .content("{\"token\":\"" + m.group(1) + "\",\"neu\":\"Blaue-Tanne-Kevelaer-49\"}")).andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json")
                .content("{\"email\":\"karl@example.org\",\"password\":\"Blaue-Tanne-Kevelaer-49\"}")).andExpect(status().isOk());
        // Token nur einmal nutzbar
        mvc.perform(post("/api/auth/password-reset").with(csrf()).contentType("application/json")
                .content("{\"token\":\"" + m.group(1) + "\",\"neu\":\"Gruene-Wiese-Rhein-77\"}")).andExpect(status().isUnprocessableContent());

        // Provision geht an den erfassenden Vertriebler
        orders.markHandedOver(UUID.fromString(id), "P-9", admin.id());
        orders.decide(UUID.fromString(id), OrderStatus.ANGENOMMEN, admin.id(), null);
        var row = waitFor(() -> commissions.overview(vertrieb, null, null).positionen().stream().findFirst());
        assertThat(row.vermittler()).isEqualTo("Vera Vertrieb");
    }

    @Test
    void passwortVergessenVerraetKeineKontenUndFunktioniert() throws Exception {
        identity.register("kunde@test.de", PW, "K", "Kunde", Set.of(Role.PRIVATKUNDE));
        mvc.perform(post("/api/auth/password-reset/request").with(csrf()).contentType("application/json")
                .content("{\"email\":\"unbekannt@test.de\"}")).andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/password-reset/request").with(csrf()).contentType("application/json")
                .content("{\"email\":\"kunde@test.de\"}")).andExpect(status().isNoContent());
        var k = identity.findByEmail("kunde@test.de").orElseThrow();
        String mail = communication.forBezug("Konto:" + k.id()).getFirst().getText();
        Matcher m = Pattern.compile("token=([\\w-]{40,})").matcher(mail);
        assertThat(m.find()).isTrue();
        mvc.perform(post("/api/auth/password-reset").with(csrf()).contentType("application/json")
                .content("{\"token\":\"" + m.group(1) + "\",\"neu\":\"passwort-passwort\"}")).andExpect(status().isUnprocessableContent());
        mvc.perform(post("/api/auth/password-reset").with(csrf()).contentType("application/json")
                .content("{\"token\":\"" + m.group(1) + "\",\"neu\":\"Sicheres-Neues-Kennwort-1\"}")).andExpect(status().isNoContent());
        assertThat(communication.forBezug("Konto:" + identity.findByEmail("unbekannt@test.de").map(CurrentUser::id).orElse(null))).isEmpty();
    }

    private static MockMultipartFile scan() { return new MockMultipartFile("datei", "scan.pdf", "application/pdf", "%PDF-1.7\n%%EOF".getBytes()); }

    private RequestPostProcessor as(CurrentUser u) { return authentication(TestAuth.of(identity, u.email())); }
}
