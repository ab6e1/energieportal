package de.energieportal;

import de.energieportal.catalog.*;
import de.energieportal.distribution.DistributionService;
import de.energieportal.distribution.IntegrationsTyp;
import de.energieportal.handover.HandoverService;
import de.energieportal.identity.CurrentUser;
import de.energieportal.identity.IdentityService;
import de.energieportal.identity.Role;
import de.energieportal.audit.AuditService;
import de.energieportal.ordering.Enums.*;
import de.energieportal.ordering.Order;
import de.energieportal.ordering.OrderData;
import de.energieportal.ordering.OrderService;
import de.energieportal.shared.DomainException;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class OrderFlowIntegrationTest {
    @Autowired IdentityService identity;
    @Autowired DistributionService distributions;
    @Autowired TariffService tariffs;
    @Autowired OrderService orders;
    @Autowired HandoverService handovers;
    @Autowired AuditService audit;
    @Autowired JdbcClient jdbc;

    CurrentUser admin1, admin2, kunde, backoffice;
    Tariff tarif;

    @BeforeEach
    void setUp() {
        jdbc.sql("ALTER TABLE audit.audit_entry DISABLE TRIGGER audit_entry_immutable").update();
        jdbc.sql("TRUNCATE audit.audit_entry, handover.uebergabe, ordering.consent, ordering.auftrag, catalog.tariff, distribution.distribution, identity.user_account, event_publication").update();
        jdbc.sql("ALTER TABLE audit.audit_entry ENABLE TRIGGER audit_entry_immutable").update();
        String pw = "Test-Passwort-123";
        admin1 = identity.register("a1@test", pw, "A", "Eins", Set.of(Role.ADMIN));
        admin2 = identity.register("a2@test", pw, "A", "Zwei", Set.of(Role.ADMIN));
        kunde = identity.register("k@test", pw, "Erika", "Musterfrau", Set.of(Role.PRIVATKUNDE));
        backoffice = identity.register("b@test", pw, "B", "Office", Set.of(Role.BACKOFFICE));
        var d = distributions.create("POWERCOWNT", IntegrationsTyp.ASSISTIERT_MANUELL, null, null);
        tarif = tariffs.createDraft(new TariffData(d.getId(), Kundengruppe.PRIVAT, Sparte.STROM, "Test Strom",
                "L GmbH", "Str. 1, 12345 Ort", "AG Ort", "HRB 1", "Tel", new BigDecimal("30"), new BigDecimal("10"), 12,
                "v", "k", "g", "p", null, "LASTSCHRIFT,UEBERWEISUNG", "h", "s", "w", false, "", "AGB1",
                LocalDate.now().minusDays(1), null), admin1.id());
    }

    @Test
    void vierAugenPrinzipBeiTariffreigabe() {
        assertThatThrownBy(() -> tariffs.release(tarif.getId(), admin1.id()))
                .isInstanceOf(DomainException.class).hasMessageContaining("Vier-Augen");
        assertThat(tariffs.release(tarif.getId(), admin2.id()).getStatus()).isEqualTo(TariffStatus.FREIGEGEBEN);
    }

    @Test
    void auftragDurchlaeuftPilotprozessUndWirdProtokolliert() throws Exception {
        tariffs.release(tarif.getId(), admin2.id());
        Order o = orders.createDraft(kunde, data(Wechselart.LIEFERANTENWECHSEL));

        // Fehlende Pflicht-Einwilligung (Kündigungsvollmacht) → abgelehnt
        assertThatThrownBy(() -> orders.submit(kunde, o.getId(), consents(false), "Erika Musterfrau", "127.0.0.1", "key-1"))
                .isInstanceOf(DomainException.class)
                .satisfies(e -> assertThat(((DomainException) e).errors()).anyMatch(s -> s.contains("KUENDIGUNGSVOLLMACHT")));

        Order submitted = orders.submit(kunde, o.getId(), consents(true), "Erika Musterfrau", "127.0.0.1", "key-1");
        assertThat(submitted.getStatus()).isEqualTo(OrderStatus.EINGEREICHT);
        assertThat(submitted.getJahreskostenEur()).isEqualByComparingTo("870.00");
        // Idempotenz: gleicher Schlüssel liefert denselben Auftrag
        assertThat(orders.submit(kunde, o.getId(), consents(true), "Erika Musterfrau", "127.0.0.1", "key-1").getId()).isEqualTo(o.getId());
        // Alle Einwilligungstypen gespeichert, vorzeitige Belieferung nicht vorausgewählt
        assertThat(orders.consentsOf(o.getId())).hasSize(ConsentTyp.values().length)
                .anyMatch(c -> c.getTyp() == ConsentTyp.VORZEITIGE_BELIEFERUNG && !c.isErteilt());

        // Asynchroner Listener legt die Übergabeaufgabe an
        var h = waitFor(() -> handovers.all().stream().filter(x -> x.getAuftragId().equals(o.getId())).findFirst());
        handovers.complete(h.getId(), "PC-1", backoffice.id());
        assertThat(orders.get(o.getId()).getStatus()).isEqualTo(OrderStatus.UEBERGEBEN);
        assertThat(orders.decide(o.getId(), OrderStatus.ANGENOMMEN, backoffice.id(), null).getStatus()).isEqualTo(OrderStatus.ANGENOMMEN);

        assertThat(audit.forObject(o.getId().toString())).extracting(AuditService.Entry::aktion)
                .containsExactly("AUFTRAG_EINGEREICHT", "AUFTRAG_STATUS_UEBERGEBEN", "UEBERGABE_ERLEDIGT", "AUFTRAG_STATUS_ANGENOMMEN");
        assertThat(audit.verifyChain()).isEqualTo(-1);

        // Audit-Log ist unveränderlich
        assertThatThrownBy(() -> jdbc.sql("UPDATE audit.audit_entry SET details = 'x'").update()).hasMessageContaining("unveraenderlich");
        // IBAN liegt verschlüsselt in der Datenbank
        String raw = jdbc.sql("SELECT iban_enc FROM ordering.auftrag WHERE id = ?").param(o.getId()).query(String.class).single();
        assertThat(raw).startsWith("v1:").doesNotContain("DE89");
    }

    @Test
    void neueinzugInTarifOhneEinzugWirdAbgelehnt() {
        tariffs.release(tarif.getId(), admin2.id());
        Order o = orders.createDraft(kunde, data(Wechselart.EINZUG));
        assertThatThrownBy(() -> orders.submit(kunde, o.getId(), consents(true), "Erika Musterfrau", "127.0.0.1", "key-2"))
                .isInstanceOf(DomainException.class)
                .satisfies(e -> assertThat(((DomainException) e).errors()).contains("Dieser Tarif ist für Neueinzüge nicht verfügbar"));
    }

    @Test
    void fremderKundeSiehtAuftragNicht() {
        tariffs.release(tarif.getId(), admin2.id());
        Order o = orders.createDraft(kunde, data(Wechselart.SCHNELLSTMOEGLICH));
        CurrentUser other = identity.register("x@test", "Test-Passwort-123", "X", "Y", Set.of(Role.PRIVATKUNDE));
        assertThatThrownBy(() -> orders.ownOrder(other, o.getId())).isInstanceOf(DomainException.class);
    }

    private OrderData data(Wechselart w) {
        return new OrderData(tarif.getId(), 2500, "Frau", null, "Erika", "Musterfrau", null, LocalDate.of(1985, 5, 5),
                "DE", "47623", "Kevelaer", "Hauptstraße", "1", null, null, null, "erika@example.org",
                Zahlungsart.LASTSCHRIFT, "Erika Musterfrau", "DE89 3704 0044 0532 0130 00", null, null,
                w, LocalDate.now().plusMonths(1), "Z123", "41373559241", null, null, "Stadtwerke X", "4711", null, false);
    }

    private static Map<ConsentTyp, Boolean> consents(boolean withVollmacht) {
        Map<ConsentTyp, Boolean> m = new EnumMap<>(ConsentTyp.class);
        m.put(ConsentTyp.AGB, true);
        m.put(ConsentTyp.DATENSCHUTZ, true);
        m.put(ConsentTyp.WIDERRUFSBELEHRUNG, true);
        m.put(ConsentTyp.SEPA_MANDAT, true);
        if (withVollmacht) m.put(ConsentTyp.KUENDIGUNGSVOLLMACHT, true);
        return m;
    }

    private static <T> T waitFor(java.util.function.Supplier<Optional<T>> s) throws InterruptedException {
        for (int i = 0; i < 50; i++) {
            Optional<T> v = s.get();
            if (v.isPresent()) return v.get();
            Thread.sleep(100);
        }
        throw new AssertionError("Zeitüberschreitung");
    }
}
