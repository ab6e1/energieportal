package de.energieportal;

import org.springframework.jdbc.core.simple.JdbcClient;

/** Hilfsfunktionen für Integrationstests: wartet auf asynchrone Listener und leert alle Modultabellen. */
final class TestDb {
    private TestDb() {}

    static void reset(JdbcClient jdbc) throws InterruptedException {
        for (int i = 0; i < 100; i++) {
            Integer open = jdbc.sql("SELECT count(*) FROM event_publication WHERE completion_date IS NULL").query(Integer.class).single();
            if (open == 0) break;
            Thread.sleep(100);
        }
        Thread.sleep(150); // laufende Listener-Transaktionen abschließen lassen
        jdbc.sql("ALTER TABLE audit.audit_entry DISABLE TRIGGER audit_entry_immutable").update();
        jdbc.sql("TRUNCATE audit.audit_entry, identity.passwort_token, commissions.provision, commissions.regel, meetings.teilnehmer, meetings.termin, business.angebot, business.anfrage, communication.nachricht, documents.dokument, declarations.erklaerung, handover.uebergabe, ordering.consent, ordering.auftrag, catalog.tariff, distribution.distribution, identity.user_account, event_publication").update();
        jdbc.sql("ALTER TABLE audit.audit_entry ENABLE TRIGGER audit_entry_immutable").update();
    }
}
