package de.energieportal.declarations;

import de.energieportal.communication.CommunicationService;
import de.energieportal.declarations.Declaration.*;
import de.energieportal.identity.CurrentUser;
import de.energieportal.ordering.Enums.OrderStatus;
import de.energieportal.ordering.Order;
import de.energieportal.ordering.OrderService;
import de.energieportal.shared.DomainException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Nimmt Widerruf und Kündigung entgegen. Jede Erklärung wird gespeichert, auch wenn sie keinem Auftrag zugeordnet
 * werden kann (die Erklärung ist mit Zugang wirksam; die Zuordnung erfolgt notfalls manuell im Back-Office).
 */
@Service
public class DeclarationService {
    static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("dd.MM.yyyy 'um' HH:mm:ss 'Uhr'").withZone(ZoneId.of("Europe/Berlin"));
    static final DateTimeFormatter D = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final DeclarationRepository repo;
    private final OrderService orders;
    private final CommunicationService communication;
    private final ApplicationEventPublisher events;

    DeclarationService(DeclarationRepository repo, OrderService orders, CommunicationService communication, ApplicationEventPublisher events) {
        this.repo = repo;
        this.orders = orders;
        this.communication = communication;
        this.events = events;
    }

    public record Receipt(UUID id, Typ typ, Instant eingangAm, String inhalt) {}

    @Transactional
    public Receipt revoke(String name, String kennung, String email, Optional<CurrentUser> user, String ip) {
        Declaration d = new Declaration(Typ.WIDERRUF, name.trim(), norm(kennung), email.trim(), null, null, null, null,
                user.map(CurrentUser::id).orElse(null), ip);
        match(d, name);
        repo.save(d);
        String inhalt = "Hiermit widerrufe ich den von mir abgeschlossenen Vertrag.\nName: " + d.getName()
                + "\nVertragskennung: " + nz(d.getVertragskennung()) + "\nE-Mail für die Bestätigung: " + d.getEmail();
        return confirm(d, "Eingangsbestätigung Ihres Widerrufs", inhalt);
    }

    @Transactional
    public Receipt terminate(String name, String kennung, String anschrift, String email, Kuendigungsart art,
                             LocalDate zum, String grund, Optional<CurrentUser> user, String ip) {
        if (art == Kuendigungsart.AUSSERORDENTLICH && (grund == null || grund.isBlank()))
            throw DomainException.invalid("Bitte den Grund der außerordentlichen Kündigung angeben.");
        if (zum != null && zum.isBefore(LocalDate.now())) throw DomainException.invalid("Der Kündigungszeitpunkt liegt in der Vergangenheit.");
        Declaration d = new Declaration(Typ.KUENDIGUNG, name.trim(), norm(kennung), email.trim(), trim(anschrift), art, zum,
                trim(grund), user.map(CurrentUser::id).orElse(null), ip);
        match(d, name);
        repo.save(d);
        String inhalt = "Hiermit kündige ich den folgenden Vertrag.\nArt der Kündigung: "
                + (art == Kuendigungsart.ORDENTLICH ? "ordentliche Kündigung" : "außerordentliche Kündigung")
                + (d.getGrund() != null ? "\nGrund: " + d.getGrund() : "")
                + "\nName: " + d.getName()
                + (d.getAnschrift() != null ? "\nAnschrift: " + d.getAnschrift() : "")
                + "\nVertragskennung: " + nz(d.getVertragskennung())
                + "\nBeendigung zum: " + (zum == null ? "nächstmöglichen Zeitpunkt" : D.format(zum))
                + "\nE-Mail für die Bestätigung: " + d.getEmail();
        return confirm(d, "Eingangsbestätigung Ihrer Kündigung", inhalt);
    }

    @Transactional
    public Receipt requestDeletion(CurrentUser user, String grund, String ip) {
        Declaration d = new Declaration(Typ.LOESCHUNG, user.vorname() + " " + user.nachname(), null, user.email(), null, null,
                null, trim(grund), user.id(), ip);
        repo.save(d);
        String inhalt = "Antrag auf Löschung meiner personenbezogenen Daten (Art. 17 DSGVO)."
                + (d.getGrund() != null ? "\nBegründung: " + d.getGrund() : "")
                + "\nHinweis: Daten, die gesetzlichen Aufbewahrungspflichten unterliegen (z. B. § 257 HGB, § 147 AO), werden bis zum Fristende gesperrt statt gelöscht.";
        return confirm(d, "Eingangsbestätigung Ihres Löschantrags", inhalt);
    }

    private void match(Declaration d, String name) {
        if (d.getVertragskennung() == null) return;
        orders.findByVertragskennung(d.getVertragskennung())
                .filter(o -> o.getNachname() != null && name.toLowerCase(Locale.ROOT).contains(o.getNachname().toLowerCase(Locale.ROOT)))
                .ifPresent(o -> d.match(o.getId(), d.getTyp() == Typ.WIDERRUF ? o.isRevocable() : null));
    }

    /** § 356a Abs. 3 / § 312k Abs. 4 BGB: unverzügliche Eingangsbestätigung mit Inhalt, Datum und Uhrzeit (Textform). */
    private Receipt confirm(Declaration d, String subject, String inhalt) {
        String text = "Guten Tag " + d.getName() + ",\n\nwir bestätigen den Eingang Ihrer folgenden Erklärung am "
                + DT.format(d.getEingangAm()) + ":\n\n" + inhalt + "\n\nReferenz: " + d.getId()
                + "\n\nWir leiten Ihre Erklärung an den Lieferanten weiter. Bitte bewahren Sie diese E-Mail auf.\n\nIhr Energieportal\n";
        communication.queue(d.getEmail(), subject, text, null, "Erklaerung:" + d.getId());
        events.publishEvent(new DeclarationEvents.DeclarationReceived(d.getId(), d.getTyp(), d.getAuftragId(), inhalt, d.ip()));
        return new Receipt(d.getId(), d.getTyp(), d.getEingangAm(), inhalt);
    }

    // ---------- Back-Office ----------

    @Transactional(readOnly = true)
    public List<Declaration> all() { return repo.findAllByOrderByEingangAmDesc(); }

    @Transactional(readOnly = true)
    public List<Declaration> mine(CurrentUser user) { return repo.findByKundeUserIdOrderByEingangAmDesc(user.id()); }

    @Transactional(readOnly = true)
    public List<Declaration> forOrder(UUID orderId) { return repo.findByAuftragIdOrderByEingangAm(orderId); }

    @Transactional
    public Declaration assignOrder(UUID id, String kennung) {
        Declaration d = get(id);
        Order o = orders.findByVertragskennung(kennung).orElseThrow(() -> DomainException.notFound("Auftrag mit dieser Vertragskennung"));
        d.match(o.getId(), d.getTyp() == Typ.WIDERRUF ? !d.getEingangAm().isAfter(Objects.requireNonNullElse(o.widerrufBis(), Instant.MIN)) : null);
        return d;
    }

    @Transactional
    public Declaration forwarded(UUID id, UUID user, String note) {
        Declaration d = get(id);
        try { d.forwarded(user, note); } catch (IllegalStateException e) { throw DomainException.conflict(e.getMessage()); }
        events.publishEvent(new DeclarationEvents.DeclarationProcessed(d.getId(), d.getTyp(), d.getStatus(), user, note));
        return d;
    }

    /**
     * Abschluss: Übernahme in den Auftragsstatus und Bestätigung an den Kunden in Textform.
     * Bei Kündigung ist {@code wirksamZum} das vom Lieferanten bestätigte Vertragsende.
     */
    @Transactional
    public Declaration done(UUID id, UUID user, String note, LocalDate wirksamZum) {
        Declaration d = get(id);
        if (d.getTyp() != Typ.LOESCHUNG && d.getAuftragId() == null)
            throw DomainException.invalid("Bitte die Erklärung zuerst einem Auftrag zuordnen.");
        if (d.getTyp() == Typ.KUENDIGUNG && wirksamZum == null)
            throw DomainException.invalid("Bitte das vom Lieferanten bestätigte Vertragsende angeben.");
        try { d.done(user, note); } catch (IllegalStateException e) { throw DomainException.conflict(e.getMessage()); }
        switch (d.getTyp()) {
            case WIDERRUF -> {
                orders.close(d.getAuftragId(), OrderStatus.WIDERRUFEN, user, "Widerruf " + d.getId());
                communication.queue(d.getEmail(), "Ihr Widerruf wurde bearbeitet",
                        "Guten Tag " + d.getName() + ",\n\nIhr Widerruf vom " + DT.format(d.getEingangAm())
                                + " (Vertragskennung " + d.getVertragskennung() + ") wurde an den Lieferanten weitergeleitet und bearbeitet."
                                + "\n\nWichtig: Wurde Ihr bisheriger Vertrag bereits gekündigt, sichert die Grund- bzw. Ersatzversorgung "
                                + "Ihre Belieferung. Bitte wählen Sie zeitnah einen neuen Tarif.\n\nIhr Energieportal\n",
                        null, "Erklaerung:" + d.getId());
            }
            case KUENDIGUNG -> {
                orders.close(d.getAuftragId(), OrderStatus.GEKUENDIGT, user, "Kündigung " + d.getId());
                communication.queue(d.getEmail(), "Bestätigung Ihrer Kündigung",
                        "Guten Tag " + d.getName() + ",\n\nwir bestätigen Ihre Kündigung vom " + DT.format(d.getEingangAm())
                                + " (Vertragskennung " + d.getVertragskennung() + "). Der Vertrag endet zum " + D.format(wirksamZum)
                                + ".\n\nIhr Energieportal\n", null, "Erklaerung:" + d.getId());
            }
            case LOESCHUNG -> communication.queue(d.getEmail(), "Ihr Löschantrag wurde bearbeitet",
                    "Guten Tag " + d.getName() + ",\n\nIhr Löschantrag wurde bearbeitet." + (note == null ? "" : "\n\n" + note)
                            + "\n\nIhr Energieportal\n", null, "Erklaerung:" + d.getId());
        }
        events.publishEvent(new DeclarationEvents.DeclarationProcessed(d.getId(), d.getTyp(), d.getStatus(), user, note));
        return d;
    }

    Declaration get(UUID id) { return repo.findById(id).orElseThrow(() -> DomainException.notFound("Erklärung")); }

    private static String norm(String k) { return k == null || k.isBlank() ? null : k.trim().toUpperCase(Locale.ROOT); }
    private static String trim(String s) { return s == null || s.isBlank() ? null : s.trim(); }
    private static String nz(String s) { return s == null ? "–" : s; }
}
