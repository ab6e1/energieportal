package de.energieportal;

import de.energieportal.business.BusinessService;
import de.energieportal.business.Inquiry;
import de.energieportal.business.Offer;
import de.energieportal.catalog.*;
import de.energieportal.commissions.Commission;
import de.energieportal.commissions.CommissionService;
import de.energieportal.communication.CommunicationService;
import de.energieportal.distribution.Distribution;
import de.energieportal.distribution.DistributionService;
import de.energieportal.distribution.IntegrationsTyp;
import de.energieportal.identity.CurrentUser;
import de.energieportal.identity.IdentityService;
import de.energieportal.identity.Role;
import de.energieportal.meetings.Meeting;
import de.energieportal.meetings.MeetingService;
import de.energieportal.ordering.Enums.*;
import de.energieportal.ordering.Order;
import de.energieportal.ordering.OrderData;
import de.energieportal.ordering.OrderService;
import de.energieportal.shared.DomainException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static de.energieportal.DeclarationsAndSecurityIntegrationTest.waitFor;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GewerbeTermineProvisionenIntegrationTest {
    static final String PW = "Test-Zugang-4711";
    @Autowired IdentityService identity;
    @Autowired DistributionService distributions;
    @Autowired TariffService tariffs;
    @Autowired OrderService orders;
    @Autowired BusinessService business;
    @Autowired MeetingService meetings;
    @Autowired CommissionService commissions;
    @Autowired CommunicationService communication;
    @Autowired JdbcClient jdbc;
    @Autowired MockMvc mvc;

    CurrentUser admin, admin2, vertrieb, vertrieb2, kunde, backoffice;
    Distribution dist;

    @BeforeEach
    void setUp() throws Exception {
        TestDb.reset(jdbc);
        admin = identity.register("a1@test.de", PW, "A", "Eins", Set.of(Role.ADMIN));
        admin2 = identity.register("a2@test.de", PW, "A", "Zwei", Set.of(Role.ADMIN));
        vertrieb = identity.register("v1@test.de", PW, "Vera", "Vertrieb", Set.of(Role.VERTRIEB));
        vertrieb2 = identity.register("v2@test.de", PW, "Volker", "Verkauf", Set.of(Role.VERTRIEB));
        backoffice = identity.register("bo@test.de", PW, "B", "Office", Set.of(Role.BACKOFFICE));
        kunde = identity.register("kunde@test.de", PW, "Erika", "Musterfrau", Set.of(Role.PRIVATKUNDE));
        dist = distributions.create("POWERCOWNT", IntegrationsTyp.ASSISTIERT_MANUELL, null, null);
    }

    // ---------- Gewerbe ----------

    @Test
    void gewerbeAnfrageAngebotOnlineAnnahmeMitProvision() throws Exception {
        mvc.perform(post("/api/public/gewerbe/anfrage").with(csrf()).contentType("application/json").content("""
                {"firma":"Bäckerei Beispiel GmbH","ansprechpartner":"Max Beispiel","email":"MAX@example.org","plz":"47623",
                 "ort":"Kevelaer","stromKwh":60000,"abnahmestellen":2,"datenschutzGelesen":true}"""))
                .andExpect(status().isCreated());
        // ohne Kenntnisnahme der Datenschutzhinweise abgewiesen
        mvc.perform(post("/api/public/gewerbe/anfrage").with(csrf()).contentType("application/json").content("""
                {"firma":"X","ansprechpartner":"Y","email":"y@example.org","plz":"47623","stromKwh":1,"datenschutzGelesen":false}"""))
                .andExpect(status().isBadRequest());
        Inquiry a = business.inquiries().getFirst();
        assertThat(a.getEmail()).isEqualTo("max@example.org");
        assertThat(communication.forBezug("Anfrage:" + a.getId())).hasSize(1);

        Offer o = business.createOffer(a.getId(), offer(null), vertrieb);
        assertThat(o.getJahreskostenNettoEur()).isEqualByComparingTo("15960.00"); // 60000*25ct + 12*80
        business.send(o.getId(), vertrieb);
        String mail = communication.forBezug("Angebot:" + o.getId()).getFirst().getText();
        Matcher m = Pattern.compile("/angebot/([A-Za-z0-9_-]{40,})").matcher(mail);
        assertThat(m.find()).isTrue();
        String token = m.group(1);
        assertThat(jdbc.sql("SELECT token_hash FROM business.angebot").query(String.class).single()).isNotEqualTo(token);

        mvc.perform(get("/api/public/angebot/" + token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.firma").value("Bäckerei Beispiel GmbH"))
                .andExpect(jsonPath("$.angebot.tokenHash").doesNotExist());
        mvc.perform(get("/api/public/angebot/" + token + "/pdf")).andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"));
        mvc.perform(get("/api/public/angebot/falsch-falsch-falsch-falsch")).andExpect(status().isNotFound());

        // Regel für GEWERBE: 100 € fix + 2 €/MWh → 220 €
        commissions.addRule(dist.getId(), "STROM", "GEWERBE", new BigDecimal("100"), new BigDecimal("2"), LocalDate.now().minusDays(1), admin.id());
        mvc.perform(post("/api/public/angebot/" + token + "/annehmen").with(csrf()).contentType("application/json")
                .content("{\"name\":\"Max Beispiel\",\"vertretungsberechtigt\":true}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ANGENOMMEN"));
        // Link nach Annahme entwertet
        mvc.perform(get("/api/public/angebot/" + token)).andExpect(status().isNotFound());
        assertThat(business.inquiry(a.getId()).getStatus()).isEqualTo(Inquiry.Status.GEWONNEN);

        var c = waitFor(() -> commissions.overview(vertrieb, null, null).positionen().stream().findFirst());
        assertThat(c.provision().getBetragEur()).isEqualByComparingTo("220.00");
        assertThat(c.provision().getQuelle()).isEqualTo(Commission.Quelle.ANGEBOT);
        assertThat(commissions.overview(vertrieb2, null, null).positionen()).isEmpty(); // nur eigene Provisionen
        assertThat(commissions.overview(admin, null, null).positionen()).hasSize(1);
    }

    @Test
    void offlineAnnahmeNurMitPdfUndVereinbarterProvision() throws Exception {
        Inquiry a = business.submitInquiry(new BusinessService.InquiryData("Firma", "Ina", "ina@example.org", null, "47623",
                null, null, 200000, 1, null), "127.0.0.1");
        Offer o = business.createOffer(a.getId(), offer(new BigDecimal("500")), vertrieb);
        assertThatThrownBy(() -> business.acceptOffline(o.getId(), "Ina", "x.pdf", "%PDF-1.7 x".getBytes(), vertrieb))
                .hasMessageContaining("versendet");
        business.send(o.getId(), vertrieb);
        mvc.perform(multipart("/api/vertrieb/angebote/" + o.getId() + "/offline-annahme")
                        .file(new MockMultipartFile("datei", "scan.pdf", "application/pdf", "<html>".getBytes()))
                        .param("unterzeichner", "Ina").with(csrf()).with(user(vertrieb)))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(multipart("/api/vertrieb/angebote/" + o.getId() + "/offline-annahme")
                        .file(new MockMultipartFile("datei", "scan.pdf", "application/pdf", "%PDF-1.7\n%%EOF".getBytes()))
                        .param("unterzeichner", "Ina Inhaberin").with(csrf()).with(user(vertrieb)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.annahmeWeg").value("OFFLINE"));
        // Privatkunde hat keinen Zugriff auf den Vertriebsbereich
        mvc.perform(get("/api/vertrieb/anfragen").with(user(kunde))).andExpect(status().isForbidden());
        var c = waitFor(() -> commissions.overview(vertrieb, null, null).positionen().stream().findFirst());
        assertThat(c.provision().getBetragEur()).isEqualByComparingTo("500.00");
    }

    // ---------- Provisionen Privatkunden ----------

    @Test
    void provisionEntstehtMitAnnahmeUndWirdBeiWiderrufStorniert() throws Exception {
        commissions.addRule(dist.getId(), "STROM", "PRIVAT", new BigDecimal("30"), new BigDecimal("5"), LocalDate.now().minusDays(1), admin.id());
        Order order = privateOrder();
        orders.markHandedOver(order.getId(), "P-1", backoffice.id());
        orders.decide(order.getId(), OrderStatus.ANGENOMMEN, backoffice.id(), null);
        var row = waitFor(() -> commissions.overview(admin, null, null).positionen().stream().findFirst());
        assertThat(row.provision().getBetragEur()).isEqualByComparingTo("42.50"); // 30 + 5 × 2,5 MWh
        assertThat(row.vermittler()).isEqualTo("Online-Direktabschluss");
        assertThat(row.provision().getVermittlerUserId()).isNull();

        commissions.settle(List.of(row.provision().getId()), "RE-2026-12");
        orders.close(order.getId(), OrderStatus.WIDERRUFEN, backoffice.id(), "Widerruf");
        var storno = waitFor(() -> commissions.overview(admin, null, null).positionen().stream()
                .filter(r -> r.provision().getStatus() == Commission.Status.STORNIERT).findFirst());
        assertThat(storno.provision().isRueckforderung()).isTrue();
        assertThat(commissions.csv(admin, null, null)).contains(order.getVertragskennung()).contains("42,50").contains("Rückforderung");
        mvc.perform(get("/api/commissions").with(user(kunde))).andExpect(status().isForbidden());
    }

    @Test
    void csvSchuetztVorFormelInjection() {
        assertThat(CommissionService.csvCell("=HYPERLINK(\"x\")")).startsWith("\"'=");
        assertThat(CommissionService.csvCell("Normal")).isEqualTo("Normal");
    }

    // ---------- Termine ----------

    @Test
    void terminMitExternemTeilnehmerUndSigniertemJitsiLink() throws Exception {
        Instant beginn = Instant.now().plus(Duration.ofMinutes(5));
        Meeting m = meetings.create(vertrieb, "Beratung Bäckerei", null, Meeting.Typ.KUNDENTERMIN, beginn, beginn.plus(Duration.ofMinutes(45)),
                List.of(new MeetingService.Invitee("Max Beispiel", "max@example.org"), new MeetingService.Invitee("Volker", "v2@test.de")), null);
        assertThat(m.getTeilnehmer()).hasSize(3);
        String mail = communication.forBezug("Termin:" + m.getId()).stream().filter(x -> x.getEmpfaenger().equals("max@example.org"))
                .findFirst().orElseThrow().getText();
        Matcher t = Pattern.compile("/termin/([A-Za-z0-9_-]{40,})").matcher(mail);
        assertThat(t.find()).isTrue();

        MeetingService.Join join = meetings.joinByToken(t.group(1));
        String jwt = join.url().substring(join.url().indexOf("?jwt=") + 5);
        String[] parts = jwt.split("\\.");
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("dev-only-jitsi-secret-change-me-in-production!".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String sig = Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII)));
        assertThat(parts[2]).isEqualTo(sig);
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        assertThat(payload).contains("\"iss\":\"energieportal\"", "\"aud\":\"jitsi\"", "\"name\":\"Max Beispiel\"", "\"moderator\":\"false\"");
        assertThat(join.url()).contains("/ep-");

        // Organisator ist Moderator, interner Teilnehmer sieht den Termin, Fremde nicht
        assertThat(meetings.join(m.getId(), vertrieb).url()).isNotBlank();
        assertThat(meetings.upcoming(vertrieb2)).extracting(Meeting::getId).contains(m.getId());
        assertThatThrownBy(() -> meetings.join(m.getId(), kunde)).isInstanceOf(DomainException.class);

        meetings.cancel(m.getId(), vertrieb);
        assertThatThrownBy(() -> meetings.joinByToken(t.group(1))).isInstanceOf(DomainException.class);
    }

    @Test
    void raumOeffnetErst15MinutenVorBeginnUndTeammeetingNurIntern() {
        Instant morgen = Instant.now().plus(Duration.ofDays(1));
        Meeting m = meetings.create(vertrieb, "Später", null, Meeting.Typ.KUNDENTERMIN, morgen, morgen.plus(Duration.ofHours(1)),
                List.of(new MeetingService.Invitee("K", "k@example.org")), null);
        assertThatThrownBy(() -> meetings.join(m.getId(), vertrieb)).hasMessageContaining("15 Minuten");
        assertThatThrownBy(() -> meetings.create(vertrieb, "Team", null, Meeting.Typ.TEAMMEETING, morgen, morgen.plus(Duration.ofHours(1)),
                List.of(new MeetingService.Invitee("K", "k@example.org")), null)).hasMessageContaining("Mitarbeitende");
        assertThatThrownBy(() -> meetings.create(kunde, "X", null, Meeting.Typ.KUNDENTERMIN, morgen, morgen.plus(Duration.ofHours(1)),
                List.of(new MeetingService.Invitee("K", "k@example.org")), null)).isInstanceOf(DomainException.class);
    }

    // ---------- Hilfen ----------

    private BusinessService.OfferData offer(BigDecimal provision) {
        return new BusinessService.OfferData(dist.getId(), "Demo-Lieferant GmbH", "STROM", 60000, new BigDecimal("25.0000"),
                new BigDecimal("80.00"), 24, LocalDate.now().plusMonths(24), LocalDate.now().plusDays(14), null, provision);
    }

    private Order privateOrder() {
        Tariff t = tariffs.createDraft(new TariffData(dist.getId(), Kundengruppe.PRIVAT, Sparte.STROM, "Test Strom",
                "L GmbH", "Str. 1, 12345 Ort", "AG Ort", "HRB 1", "Tel", new BigDecimal("30"), new BigDecimal("10"), 12,
                "v", "k", "g", "p", null, "LASTSCHRIFT,UEBERWEISUNG", "h", "s", "w", false, "", "AGB1",
                LocalDate.now().minusDays(1), null), admin.id());
        tariffs.release(t.getId(), admin2.id());
        Order o = orders.createDraft(kunde, new OrderData(t.getId(), 2500, "Frau", null, "Erika", "Musterfrau", null,
                LocalDate.of(1985, 5, 5), "DE", "47623", "Kevelaer", "Hauptstraße", "1", null, null, null, "erika@example.org",
                Zahlungsart.UEBERWEISUNG, null, null, null, null,
                Wechselart.SCHNELLSTMOEGLICH, null, "Z123", null, null, null, null, null, null, false));
        Map<ConsentTyp, Boolean> c = new EnumMap<>(ConsentTyp.class);
        for (ConsentTyp ct : List.of(ConsentTyp.AGB, ConsentTyp.DATENSCHUTZ, ConsentTyp.WIDERRUFSBELEHRUNG)) c.put(ct, true);
        return orders.submit(kunde, o.getId(), c, "Erika Musterfrau", "127.0.0.1", UUID.randomUUID().toString());
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor user(CurrentUser u) {
        return org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                .authentication(TestAuth.of(identity, u.email()));
    }
}
