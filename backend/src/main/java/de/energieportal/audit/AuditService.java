package de.energieportal.audit;

import de.energieportal.business.BusinessEvents;
import de.energieportal.catalog.TariffReleased;
import de.energieportal.meetings.MeetingService.MeetingCreated;
import de.energieportal.declarations.DeclarationEvents.DeclarationProcessed;
import de.energieportal.declarations.DeclarationEvents.DeclarationReceived;
import de.energieportal.identity.AuthEvents;
import de.energieportal.handover.HandoverEvents.CopyHelpViewed;
import de.energieportal.handover.HandoverEvents.HandoverCompleted;
import de.energieportal.ordering.Events.OrderStatusChanged;
import de.energieportal.ordering.Events.OrderSubmitted;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/**
 * R9: Unveränderliches Protokoll aller Erklärungen. Jeder Eintrag enthält den Hash des Vorgängers (Hash-Kette);
 * UPDATE/DELETE verhindert ein Datenbank-Trigger. Listener laufen synchron in der fachlichen Transaktion:
 * Ohne Protokolleintrag keine Bestellung.
 */
@Service
public class AuditService {
    static final String GENESIS = "0".repeat(64);
    private final JdbcClient jdbc;

    AuditService(JdbcClient jdbc) { this.jdbc = jdbc; }

    public record Entry(long seq, UUID id, Instant zeitpunkt, String akteur, String aktion, String objektTyp,
                        String objektId, String details, String ip, String prevHash, String hash) {}

    @Transactional(propagation = Propagation.MANDATORY)
    public void append(String akteur, String aktion, String objektTyp, String objektId, String details, String ip) {
        jdbc.sql("SELECT pg_advisory_xact_lock(424242)").query().singleRow(); // serialisiert die Kette
        String prev = jdbc.sql("SELECT hash FROM audit.audit_entry ORDER BY seq DESC LIMIT 1")
                .query(String.class).optional().orElse(GENESIS);
        UUID id = UUID.randomUUID();
        Instant ts = Instant.now().truncatedTo(ChronoUnit.MICROS);
        String hash = hash(prev, id, ts, akteur, aktion, objektTyp, objektId, details, ip);
        jdbc.sql("""
                INSERT INTO audit.audit_entry (id, zeitpunkt, akteur, aktion, objekt_typ, objekt_id, details, ip, prev_hash, hash)
                VALUES (?,?,?,?,?,?,?,?,?,?)""")
            .params(id, Timestamp.from(ts), akteur, aktion, objektTyp, objektId, details, ip, prev, hash).update();
    }

    @Transactional(readOnly = true)
    public List<Entry> forObject(String objektId) {
        return jdbc.sql("SELECT * FROM audit.audit_entry WHERE objekt_id = ? ORDER BY seq").param(objektId)
                .query((rs, i) -> map(rs)).list();
    }

    /** Prüft die gesamte Hash-Kette; liefert die erste fehlerhafte Sequenznummer oder -1. */
    @Transactional(readOnly = true)
    public long verifyChain() {
        String prev = GENESIS;
        for (Entry e : jdbc.sql("SELECT * FROM audit.audit_entry ORDER BY seq").query((rs, i) -> map(rs)).list()) {
            String expected = hash(prev, e.id(), e.zeitpunkt(), e.akteur(), e.aktion(), e.objektTyp(), e.objektId(), e.details(), e.ip());
            if (!e.prevHash().equals(prev) || !e.hash().equals(expected)) return e.seq();
            prev = e.hash();
        }
        return -1;
    }

    private static Entry map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Entry(rs.getLong("seq"), rs.getObject("id", UUID.class), rs.getTimestamp("zeitpunkt").toInstant(),
                rs.getString("akteur"), rs.getString("aktion"), rs.getString("objekt_typ"), rs.getString("objekt_id"),
                rs.getString("details"), rs.getString("ip"), rs.getString("prev_hash"), rs.getString("hash"));
    }

    static String hash(String prev, UUID id, Instant ts, Object... parts) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            StringBuilder sb = new StringBuilder(prev).append('|').append(id).append('|').append(ts.toEpochMilli() * 1000 + (ts.getNano() / 1000) % 1000);
            for (Object p : parts) sb.append('|').append(p == null ? "" : p.toString().replace("|", "\\|"));
            return HexFormat.of().formatHex(md.digest(sb.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------- Listener ----------

    @EventListener
    void on(BusinessEvents.InquiryReceived e) { append("extern", "GEWERBE_ANFRAGE", "Anfrage", e.anfrageId().toString(), "firma=" + e.firma(), e.ip()); }

    @EventListener
    void on(BusinessEvents.OfferSent e) { append(e.akteur().toString(), "ANGEBOT_VERSENDET", "Angebot", e.angebotId().toString(), "nummer=" + e.nummer(), null); }

    @EventListener
    void on(BusinessEvents.OfferAccepted e) {
        append(e.ip() == null ? String.valueOf(e.vermittlerUserId()) : "extern", "ANGEBOT_ANGENOMMEN_" + e.weg(), "Angebot",
                e.angebotId().toString(), "nummer=" + e.nummer() + "; name=" + e.name(), e.ip());
    }

    @EventListener
    void on(MeetingCreated e) { append(e.organisator().toString(), "TERMIN_ANGELEGT", "Termin", e.terminId().toString(), "teilnehmer=" + e.teilnehmer(), null); }

    @EventListener
    void on(OrderSubmitted e) {
        append(e.kundeUserId().toString(), "AUFTRAG_EINGEREICHT", "Auftrag", e.orderId().toString(),
                "tarif=" + e.tariffId() + "@v" + e.tariffVersion() + "; unterschrift=" + e.unterschriftName()
                        + "; einwilligungen=" + e.einwilligungen(), e.ip());
    }

    @EventListener
    void on(OrderStatusChanged e) {
        append(String.valueOf(e.akteur()), "AUFTRAG_STATUS_" + e.neu(), "Auftrag", e.orderId().toString(), e.bemerkung(), null);
    }

    @EventListener
    void on(TariffReleased e) {
        append(e.freigegebenVon().toString(), "TARIF_FREIGEGEBEN", "Tarif", e.tariffId().toString(),
                "tarifKey=" + e.tarifKey() + "; version=" + e.version() + "; erstelltVon=" + e.erstelltVon(), null);
    }

    @EventListener
    void on(CopyHelpViewed e) {
        append(e.akteur().toString(), "KOPIERHILFE_GEOEFFNET", "Auftrag", e.auftragId().toString(),
                "uebergabe=" + e.handoverId(), null);
    }

    @EventListener
    void on(HandoverCompleted e) {
        append(e.akteur().toString(), "UEBERGABE_ERLEDIGT", "Auftrag", e.auftragId().toString(),
                "portalNr=" + e.portalAuftragsnummer(), null);
    }

    @EventListener
    void on(DeclarationReceived e) {
        append("extern", "ERKLAERUNG_EINGEGANGEN_" + e.typ(), "Erklaerung", e.id().toString(),
                "auftrag=" + e.auftragId() + "; inhalt=" + e.inhalt().replace("\n", " / "), e.ip());
    }

    @EventListener
    void on(DeclarationProcessed e) {
        append(String.valueOf(e.akteur()), "ERKLAERUNG_" + e.status() + "_" + e.typ(), "Erklaerung", e.id().toString(), e.bemerkung(), null);
    }

    // Sicherheitsereignisse laufen außerhalb fachlicher Transaktionen; daher eigene Transaktion.
    @EventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void on(AuthEvents.LoginSucceeded e) {
        append(e.userId().toString(), e.mfa() ? "ANMELDUNG_MFA" : "ANMELDUNG", "Benutzer", e.userId().toString(), null, e.ip());
    }

    @EventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void on(AuthEvents.LoginFailed e) {
        append(null, e.locked() ? "ANMELDUNG_FEHLGESCHLAGEN_GESPERRT" : "ANMELDUNG_FEHLGESCHLAGEN", "Benutzer", e.email(), null, e.ip());
    }

    @EventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void on(AuthEvents.MfaEnrolled e) { append(e.userId().toString(), "MFA_EINGERICHTET", "Benutzer", e.userId().toString(), null, null); }

    @EventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void on(AuthEvents.PasswordChanged e) { append(e.userId().toString(), "PASSWORT_GEAENDERT", "Benutzer", e.userId().toString(), null, null); }

    @EventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void on(AuthEvents.AccountChanged e) {
        append(String.valueOf(e.akteur()), "KONTO_" + e.aenderung(), "Benutzer", e.userId().toString(), "rollen=" + e.roles(), null);
    }
}
