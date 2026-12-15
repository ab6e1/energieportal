package de.energieportal;

import de.energieportal.catalog.*;
import de.energieportal.communication.CommunicationService;
import de.energieportal.declarations.Declaration;
import de.energieportal.declarations.DeclarationService;
import de.energieportal.distribution.DistributionService;
import de.energieportal.distribution.IntegrationsTyp;
import de.energieportal.documents.DocumentService;
import de.energieportal.handover.HandoverService;
import de.energieportal.identity.CurrentUser;
import de.energieportal.identity.IdentityService;
import de.energieportal.identity.Role;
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
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DeclarationsAndSecurityIntegrationTest {
    static final String PW = "Test-Zugang-4711";
    @Autowired IdentityService identity;
    @Autowired DistributionService distributions;
    @Autowired TariffService tariffs;
    @Autowired OrderService orders;
    @Autowired HandoverService handovers;
    @Autowired DeclarationService declarations;
    @Autowired DocumentService documents;
    @Autowired CommunicationService communication;
    @Autowired JdbcClient jdbc;
    @Autowired MockMvc mvc;

    CurrentUser kunde, backoffice;
    Order order;

    @BeforeEach
    void setUp() throws Exception {
        TestDb.reset(jdbc);
        CurrentUser a1 = identity.register("a1@test.de", PW, "A", "Eins", Set.of(Role.ADMIN));
        CurrentUser a2 = identity.register("a2@test.de", PW, "A", "Zwei", Set.of(Role.ADMIN));
        kunde = identity.register("kunde@test.de", PW, "Erika", "Musterfrau", Set.of(Role.PRIVATKUNDE));
        backoffice = identity.register("bo@test.de", PW, "B", "Office", Set.of(Role.BACKOFFICE));
        var d = distributions.create("POWERCOWNT", IntegrationsTyp.ASSISTIERT_MANUELL, null, null);
        Tariff t = tariffs.createDraft(new TariffData(d.getId(), Kundengruppe.PRIVAT, Sparte.STROM, "Test Strom",
                "L GmbH", "Str. 1, 12345 Ort", "AG Ort", "HRB 1", "Tel", new BigDecimal("30"), new BigDecimal("10"), 12,
                "v", "k", "g", "p", null, "LASTSCHRIFT,UEBERWEISUNG", "h", "s", "w", false, "", "AGB1",
                LocalDate.now().minusDays(1), null), a1.id());
        tariffs.release(t.getId(), a2.id());
        Order o = orders.createDraft(kunde, new OrderData(t.getId(), 2500, "Frau", null, "Erika", "Musterfrau", null,
                LocalDate.of(1985, 5, 5), "DE", "47623", "Kevelaer", "Hauptstraße", "1", null, null, null, "erika@example.org",
                Zahlungsart.LASTSCHRIFT, "Erika Musterfrau", "DE89370400440532013000", null, null,
                Wechselart.SCHNELLSTMOEGLICH, null, "Z123", null, null, null, null, null, null, false));
        Map<ConsentTyp, Boolean> c = new EnumMap<>(ConsentTyp.class);
        for (ConsentTyp ct : List.of(ConsentTyp.AGB, ConsentTyp.DATENSCHUTZ, ConsentTyp.WIDERRUFSBELEHRUNG, ConsentTyp.SEPA_MANDAT)) c.put(ct, true);
        order = orders.submit(kunde, o.getId(), c, "Erika Musterfrau", "127.0.0.1", UUID.randomUUID().toString());
    }

    @Test
    void auftragsbestaetigungAlsPdfUndEmailWirdErzeugt() throws Exception {
        assertThat(order.getVertragskennung()).matches("EP-[2-9A-HJ-NP-Z]{8}");
        var doc = waitFor(() -> documents.mine(kunde).stream().findFirst());
        assertThat(doc.getDateiname()).endsWith(".pdf");
        var dl = documents.download(kunde, doc.getId());
        assertThat(new String(dl.content(), 0, 5)).isEqualTo("%PDF-");
        // Fremder Kunde darf das Dokument nicht laden
        CurrentUser other = identity.register("x@test.de", PW, "X", "Y", Set.of(Role.PRIVATKUNDE));
        assertThatThrownBy(() -> documents.download(other, doc.getId())).isInstanceOf(DomainException.class);
        var mail = waitFor(() -> communication.forBezug("Auftrag:" + order.getId()).stream().findFirst());
        assertThat(mail.getEmpfaenger()).isEqualTo("erika@example.org");
        assertThat(mail.getDokumentId()).isEqualTo(doc.getId());
    }

    @Test
    void widerrufOhneLoginWirdZugeordnetBestaetigtUndUebernommen() throws Exception {
        mvc.perform(post("/api/public/widerruf").with(csrf()).contentType("application/json")
                        .content("{\"name\":\"Erika Musterfrau\",\"vertragskennung\":\"" + order.getVertragskennung().toLowerCase() + "\",\"email\":\"erika@example.org\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.eingangAm").exists())
                .andExpect(jsonPath("$.inhalt").value(org.hamcrest.Matchers.containsString("widerrufe")));
        Declaration d = declarations.all().getFirst();
        assertThat(d.getAuftragId()).isEqualTo(order.getId());
        assertThat(d.getFristgerecht()).isTrue();
        assertThat(communication.forBezug("Erklaerung:" + d.getId())).singleElement()
                .satisfies(m -> assertThat(m.getText()).contains("Eingang", d.getName()));
        declarations.done(d.getId(), backoffice.id(), "an POWERCOWNT gemeldet", null);
        assertThat(orders.get(order.getId()).getStatus()).isEqualTo(OrderStatus.WIDERRUFEN);
    }

    @Test
    void kuendigungOhneZuordnungWirdTrotzdemGespeichert() throws Exception {
        mvc.perform(post("/api/public/kuendigung").with(csrf()).contentType("application/json")
                        .content("{\"name\":\"Unbekannt\",\"vertragskennung\":\"EP-XXXXXXXX\",\"email\":\"u@example.org\",\"kuendigungsart\":\"ORDENTLICH\"}"))
                .andExpect(status().isCreated());
        Declaration d = declarations.all().getFirst();
        assertThat(d.getAuftragId()).isNull();
        assertThat(d.bestaetigenBis()).isNotNull();
        assertThatThrownBy(() -> declarations.done(d.getId(), backoffice.id(), null, LocalDate.now().plusMonths(1)))
                .hasMessageContaining("zuordnen");
        // Außerordentliche Kündigung ohne Grund wird abgewiesen
        mvc.perform(post("/api/public/kuendigung").with(csrf()).contentType("application/json")
                        .content("{\"name\":\"A\",\"vertragskennung\":\"EP-1\",\"email\":\"u@example.org\",\"kuendigungsart\":\"AUSSERORDENTLICH\"}"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void kontoWirdNachFuenfFehlversuchenGesperrt() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json")
                    .content("{\"email\":\"kunde@test.de\",\"password\":\"falsch-falsch-falsch\"}")).andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json")
                .content("{\"email\":\"kunde@test.de\",\"password\":\"" + PW + "\"}")).andExpect(status().isLocked());
    }

    @Test
    void mitarbeiterMuessenMfaEinrichten() throws Exception {
        MockHttpSession s = new MockHttpSession();
        mvc.perform(post("/api/auth/login").session(s).with(csrf()).contentType("application/json")
                        .content("{\"email\":\"bo@test.de\",\"password\":\"" + PW + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("MFA_SETUP_REQUIRED"));
        // Noch nicht angemeldet: Back-Office-API gesperrt
        mvc.perform(get("/api/backoffice/handovers").session(s)).andExpect(status().isUnauthorized());
        String body = mvc.perform(get("/api/auth/mfa/setup").session(s)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String secret = body.replaceAll(".*\"secret\":\"([A-Z2-7]+)\".*", "$1");
        String code = totp(secret);
        mvc.perform(post("/api/auth/mfa/setup").session(s).with(csrf()).contentType("application/json").content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("OK"));
        mvc.perform(get("/api/backoffice/handovers").session(s)).andExpect(status().isOk());
    }

    @Test
    void datenexportEnthaeltAuftragMitMaskierterIban() throws Exception {
        MockHttpSession s = new MockHttpSession();
        mvc.perform(post("/api/auth/login").session(s).with(csrf()).contentType("application/json")
                .content("{\"email\":\"kunde@test.de\",\"password\":\"" + PW + "\"}")).andExpect(status().isOk());
        String json = mvc.perform(get("/api/me/export").session(s)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(json).contains(order.getVertragskennung(), "DE89 **** **** 3000").doesNotContain("DE89370400440532013000");
    }

    static String totp(String secret) throws Exception {
        // eigenständige Referenzimplementierung (RFC 6238) für den Test
        String a = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int buf = 0, bits = 0;
        for (char ch : secret.toCharArray()) { buf = (buf << 5) | a.indexOf(ch); bits += 5; if (bits >= 8) { out.write(buf >> (bits - 8) & 0xff); bits -= 8; } }
        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA1");
        mac.init(new javax.crypto.spec.SecretKeySpec(out.toByteArray(), "HmacSHA1"));
        byte[] h = mac.doFinal(java.nio.ByteBuffer.allocate(8).putLong(System.currentTimeMillis() / 30000).array());
        int o = h[19] & 0xf;
        int bin = ((h[o] & 0x7f) << 24) | ((h[o + 1] & 0xff) << 16) | ((h[o + 2] & 0xff) << 8) | (h[o + 3] & 0xff);
        return String.format("%06d", bin % 1_000_000);
    }

    static <T> T waitFor(java.util.function.Supplier<Optional<T>> s) throws InterruptedException {
        for (int i = 0; i < 100; i++) { var v = s.get(); if (v.isPresent()) return v.get(); Thread.sleep(100); }
        throw new AssertionError("Zeitüberschreitung");
    }
}
