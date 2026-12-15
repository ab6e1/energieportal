package de.energieportal.ordering;

import de.energieportal.catalog.PriceQuote;
import de.energieportal.catalog.Tariff;
import de.energieportal.catalog.TariffService;
import de.energieportal.catalog.TariffView;
import de.energieportal.identity.CurrentUser;
import de.energieportal.ordering.Enums.*;
import de.energieportal.ordering.Events.OrderStatusChanged;
import de.energieportal.ordering.Events.OrderSubmitted;
import de.energieportal.shared.DomainException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

/** Öffentliche Fassade des Moduls Vertragsabschluss. */
@Service
public class OrderService {
    private final OrderRepository orders;
    private final ConsentRepository consents;
    private final TariffService tariffs;
    private final ApplicationEventPublisher events;
    private final Map<ConsentTyp, String> textVersions;

    OrderService(OrderRepository orders, ConsentRepository consents, TariffService tariffs, ApplicationEventPublisher events,
                 @Value("${energieportal.legal-text-versions.agb}") String agb,
                 @Value("${energieportal.legal-text-versions.datenschutz}") String ds,
                 @Value("${energieportal.legal-text-versions.widerrufsbelehrung}") String wb) {
        this.orders = orders;
        this.consents = consents;
        this.tariffs = tariffs;
        this.events = events;
        Map<ConsentTyp, String> v = new EnumMap<>(ConsentTyp.class);
        for (ConsentTyp t : ConsentTyp.values()) v.put(t, t.name() + "-v1");
        v.put(ConsentTyp.AGB, agb);
        v.put(ConsentTyp.DATENSCHUTZ, ds);
        v.put(ConsentTyp.WIDERRUFSBELEHRUNG, wb);
        this.textVersions = Collections.unmodifiableMap(v);
    }

    // ---------- Kunde ----------

    @Transactional
    public Order createDraft(CurrentUser user, OrderData data) {
        Order o = Order.draft(user.id(), user.id());
        applyData(o, data);
        return orders.save(o);
    }

    @Transactional
    public Order updateDraft(CurrentUser user, UUID id, OrderData data) {
        Order o = ownOrder(user, id);
        if (o.getStatus() != OrderStatus.ENTWURF) throw DomainException.conflict("Der Auftrag ist bereits eingereicht.");
        applyData(o, data);
        return o;
    }

    private void applyData(Order o, OrderData d) {
        if (d.tariffId() == null) throw DomainException.invalid("Bitte einen Tarif wählen.");
        Tariff t = tariffs.get(d.tariffId());
        o.apply(d, t.getId(), t.getVersion(), t.getDistributionId(), t.getSparte().name());
    }

    @Transactional(readOnly = true)
    public List<Order> mine(CurrentUser user) { return orders.findByKundeUserIdOrderByCreatedAtDesc(user.id()); }

    @Transactional(readOnly = true)
    public Order ownOrder(CurrentUser user, UUID id) {
        Order o = get(id);
        if (!o.getKundeUserId().equals(user.id()) && !user.isStaff()) throw DomainException.notFound("Auftrag");
        return o;
    }

    public Order get(UUID id) {
        return orders.findById(id).orElseThrow(() -> DomainException.notFound("Auftrag"));
    }

    /** Zusammenfassung unmittelbar vor dem Bestellbutton (R2, § 312j BGB): Tarif-Pflichtangaben + Preis + Fehlerliste. */
    @Transactional(readOnly = true)
    public Summary summary(CurrentUser user, UUID id) {
        Order o = ownOrder(user, id);
        TariffView tv = tariffs.view(o.getTariffId(), o.getJahresverbrauchKwh() > 0 ? o.getJahresverbrauchKwh() : null);
        return new Summary(OrderView.of(o), tv, validate(o, tariffs.get(o.getTariffId())), textVersions);
    }

    public record Summary(OrderView auftrag, TariffView tarif, List<String> fehlendeAngaben, Map<ConsentTyp, String> textVersionen) {}

    /**
     * Verbindliche Bestellung ("zahlungspflichtig bestellen").
     * Idempotent über den Idempotency-Key: Wiederholte Aufrufe liefern denselben Auftrag ohne Doppelanlage.
     */
    @Transactional
    public Order submit(CurrentUser user, UUID id, Map<ConsentTyp, Boolean> given, String unterschriftName,
                        String ip, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100)
            throw DomainException.invalid("Idempotency-Key fehlt.");
        Optional<Order> existing = orders.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            if (!existing.get().getId().equals(id)) throw DomainException.conflict("Idempotency-Key bereits verwendet.");
            return existing.get();
        }
        Order o = ownOrder(user, id);
        if (o.getStatus() != OrderStatus.ENTWURF) throw DomainException.conflict("Der Auftrag ist bereits eingereicht.");

        Tariff t = tariffs.requireBookable(o.getTariffId(), o.getPlz());
        if (t.getVersion() != o.getTariffVersion()) throw DomainException.conflict("Der Tarif wurde geändert. Bitte Zusammenfassung erneut prüfen.");

        List<String> errors = new ArrayList<>(validate(o, t));
        Map<ConsentTyp, Boolean> c = given == null ? Map.of() : given;
        for (ConsentTyp typ : requiredConsents(o)) {
            if (!Boolean.TRUE.equals(c.get(typ))) errors.add("Erforderliche Bestätigung fehlt: " + typ);
        }
        String expectedName = (o.getVorname() + " " + o.getNachname()).trim();
        if (unterschriftName == null || !unterschriftName.trim().equalsIgnoreCase(expectedName))
            errors.add("Bitte zur Unterschrift Ihren vollständigen Namen (" + expectedName + ") eingeben.");
        if (!errors.isEmpty()) throw DomainException.invalid("Der Auftrag ist unvollständig.", errors);

        PriceQuote q = PriceQuote.of(t, o.getJahresverbrauchKwh());
        o.submit(unterschriftName.trim(), ip, idempotencyKey, q.jahreskostenEur(), q.abschlagEurMonat(), newVertragskennung());

        Map<String, String> audit = new TreeMap<>();
        for (ConsentTyp typ : ConsentTyp.values()) {
            boolean ok = Boolean.TRUE.equals(c.get(typ));
            // Alle Typen werden gespeichert, auch nicht erteilte (Nachweis "nicht vorausgewählt", R3).
            consents.save(new Consent(o.getId(), typ, textVersions.get(typ), ok, ip));
            audit.put(typ.name(), (ok ? "ja" : "nein") + "@" + textVersions.get(typ));
        }
        events.publishEvent(new OrderSubmitted(o.getId(), o.getDistributionId(), o.getKundeUserId(), t.getId(),
                t.getVersion(), o.getUnterschriftName(), ip, audit));
        return o;
    }

    // ---------- Vertrieb: Erfassung für Kunden, Offline-Unterschrift ----------

    @Transactional
    public Order createDraftFor(CurrentUser staff, CurrentUser kunde, OrderData data) {
        if (!staff.isStaff()) throw DomainException.forbidden();
        Order o = Order.draft(kunde.id(), staff.id());
        applyData(o, data);
        return orders.save(o);
    }

    @Transactional(readOnly = true)
    public List<Order> capturedBy(CurrentUser staff) {
        return orders.findByErfasstVonUserIdAndKundeUserIdNotOrderByCreatedAtDesc(staff.id(), staff.id());
    }

    /** Prüfung vor dem Ausdruck des Auftragsformulars (gleiche Regeln wie online). */
    @Transactional(readOnly = true)
    public List<String> missingForOffline(UUID id) {
        Order o = get(id);
        return validate(o, tariffs.get(o.getTariffId()));
    }

    /**
     * Offline-Abschluss: Der Kunde hat das ausgedruckte Auftragsformular unterschrieben (inkl. angekreuzter Erklärungen);
     * der Vertrieb erfasst die Angaben vom Papier und hinterlegt den Scan ({@code dokumentId}).
     */
    @Transactional
    public Order submitOffline(CurrentUser staff, UUID id, Map<ConsentTyp, Boolean> given, String unterschriftName,
                               LocalDate unterschriebenAm, UUID dokumentId, String idempotencyKey) {
        if (!staff.isStaff()) throw DomainException.forbidden();
        if (idempotencyKey != null) {
            Optional<Order> existing = orders.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) return existing.get();
        }
        Order o = get(id);
        if (!o.getErfasstVonUserId().equals(staff.id()) && !staff.roles().contains(de.energieportal.identity.Role.ADMIN))
            throw DomainException.notFound("Auftrag");
        if (o.getStatus() != OrderStatus.ENTWURF) throw DomainException.conflict("Der Auftrag ist bereits eingereicht.");
        if (unterschriebenAm == null || unterschriebenAm.isAfter(LocalDate.now()) || unterschriebenAm.isBefore(LocalDate.now().minusDays(30)))
            throw DomainException.invalid("Das Unterschriftsdatum muss in den letzten 30 Tagen liegen.");
        Tariff t = tariffs.requireBookable(o.getTariffId(), o.getPlz());
        if (t.getVersion() != o.getTariffVersion()) throw DomainException.conflict("Der Tarif wurde geändert. Bitte Formular neu drucken.");
        List<String> errors = new ArrayList<>(validate(o, t));
        Map<ConsentTyp, Boolean> c = given == null ? Map.of() : given;
        for (ConsentTyp typ : requiredConsents(o))
            if (!Boolean.TRUE.equals(c.get(typ))) errors.add("Auf dem Formular nicht angekreuzt: " + typ);
        String expectedName = (o.getVorname() + " " + o.getNachname()).trim();
        if (unterschriftName == null || !unterschriftName.trim().equalsIgnoreCase(expectedName))
            errors.add("Unterzeichner muss der Vertragspartner (" + expectedName + ") sein.");
        if (!errors.isEmpty()) throw DomainException.invalid("Der Auftrag ist unvollständig.", errors);

        Instant signed = unterschriebenAm.atTime(12, 0).atZone(java.time.ZoneId.of("Europe/Berlin")).toInstant();
        PriceQuote q = PriceQuote.of(t, o.getJahresverbrauchKwh());
        o.submitOffline(unterschriftName.trim(), signed, dokumentId, q.jahreskostenEur(), q.abschlagEurMonat(), newVertragskennung(), idempotencyKey);
        Map<String, String> audit = new TreeMap<>();
        for (ConsentTyp typ : ConsentTyp.values()) {
            boolean ok = Boolean.TRUE.equals(c.get(typ));
            consents.save(new Consent(o.getId(), typ, textVersions.get(typ), ok, signed, "PAPIER"));
            audit.put(typ.name(), (ok ? "ja" : "nein") + "@" + textVersions.get(typ) + "/Papier");
        }
        audit.put("erfasstDurch", staff.id().toString());
        audit.put("scan", dokumentId.toString());
        events.publishEvent(new OrderSubmitted(o.getId(), o.getDistributionId(), o.getKundeUserId(), t.getId(),
                t.getVersion(), o.getUnterschriftName(), "offline", audit));
        return o;
    }

    private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"; // ohne verwechselbare Zeichen
    private static final java.security.SecureRandom RNG = new java.security.SecureRandom();

    /** Kundenseitige Vertragskennung, z. B. EP-7KQ2M9XA (32^8 ≈ 1,1 · 10^12 Kombinationen, nicht erratbar). */
    private String newVertragskennung() {
        for (int attempt = 0; attempt < 5; attempt++) {
            StringBuilder sb = new StringBuilder("EP-");
            for (int i = 0; i < 8; i++) sb.append(ALPHABET.charAt(RNG.nextInt(ALPHABET.length())));
            if (!orders.existsByVertragskennung(sb.toString())) return sb.toString();
        }
        throw new IllegalStateException("Keine eindeutige Vertragskennung erzeugbar.");
    }

    @Transactional(readOnly = true)
    public Optional<Order> findByVertragskennung(String kennung) {
        if (kennung == null) return Optional.empty();
        return orders.findByVertragskennung(kennung.trim().toUpperCase(Locale.ROOT));
    }

    @Transactional(readOnly = true)
    public List<Order> findByKunde(UUID kundeUserId) { return orders.findByKundeUserIdOrderByCreatedAtDesc(kundeUserId); }

    /** Übernimmt einen bearbeiteten Widerruf bzw. eine bearbeitete Kündigung in den Auftragsstatus. */
    @Transactional
    public Order close(UUID orderId, OrderStatus to, UUID akteur, String bemerkung) {
        Order o = get(orderId);
        try { o.close(to); } catch (IllegalStateException | IllegalArgumentException ex) { throw DomainException.conflict(ex.getMessage()); }
        events.publishEvent(new OrderStatusChanged(o.getId(), o.getStatus(), akteur, bemerkung));
        return o;
    }

    Set<ConsentTyp> requiredConsents(Order o) {
        Set<ConsentTyp> req = EnumSet.noneOf(ConsentTyp.class);
        for (ConsentTyp t : ConsentTyp.values()) if (t.immerPflicht) req.add(t);
        if (o.getWechselart() == Wechselart.LIEFERANTENWECHSEL) req.add(ConsentTyp.KUENDIGUNGSVOLLMACHT); // R4
        if (o.getZahlungsart() == Zahlungsart.LASTSCHRIFT) req.add(ConsentTyp.SEPA_MANDAT);               // R5
        return req;
    }

    /** Fachliche Vollständigkeits- und Plausibilitätsprüfung. */
    List<String> validate(Order o, Tariff t) {
        List<String> e = new ArrayList<>();
        req(e, o.getAnrede(), "Anrede");
        req(e, o.getVorname(), "Vorname");
        req(e, o.getNachname(), "Nachname");
        if (o.getGeburtsdatum() == null) e.add("Geburtsdatum");
        else if (o.getGeburtsdatum().isAfter(LocalDate.now().minusYears(18))) e.add("Vertragspartner muss volljährig sein");
        if (o.getPlz() == null || !o.getPlz().matches("\\d{5}")) e.add("Postleitzahl (5 Ziffern)");
        req(e, o.getOrt(), "Ort");
        req(e, o.getStrasse(), "Straße");
        req(e, o.getHausnummer(), "Hausnummer");
        if (o.getEmail() == null || !o.getEmail().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) e.add("E-Mail-Adresse");
        if (o.getJahresverbrauchKwh() <= 0) e.add("Jahresverbrauch");

        if (o.getZahlungsart() == null) e.add("Zahlungsart");
        else if (o.getZahlungsart() == Zahlungsart.LASTSCHRIFT) {
            req(e, o.getKontoinhaber(), "Kontoinhaber");
            if (!Validators.isValidIban(o.getIban())) e.add("IBAN ist ungültig");
        }

        if (o.getWechselart() == null) e.add("Wechselart");
        else if (o.getWechselart() == Wechselart.EINZUG && !t.isNeueinzugErlaubt())
            e.add("Dieser Tarif ist für Neueinzüge nicht verfügbar");
        if (o.getWechselart() == Wechselart.LIEFERANTENWECHSEL) {
            req(e, o.getVorversorger(), "Bisheriger Lieferant (Vorversorger)");
            if (o.getWunschtermin() == null) e.add("Gewünschter Liefertermin");
        }
        if (o.getWunschtermin() != null && o.getWunschtermin().isBefore(LocalDate.now())) e.add("Liefertermin liegt in der Vergangenheit");
        if (isBlank(o.getMaloId()) && isBlank(o.getZaehlernummer())) e.add("Zählernummer oder Marktlokations-ID");
        if (!isBlank(o.getMaloId()) && !Validators.isValidMaLoId(o.getMaloId())) e.add("Marktlokations-ID ist ungültig (Prüfziffer)");
        if (o.getPlz() != null && !t.servesPlz(o.getPlz())) e.add("Tarif ist für diese Postleitzahl nicht verfügbar");
        return e;
    }

    private static boolean isBlank(String s) { return s == null || s.isBlank(); }
    private static void req(List<String> e, String v, String label) { if (isBlank(v)) e.add(label); }

    @Transactional(readOnly = true)
    public List<Consent> consentsOf(UUID orderId) { return consents.findByAuftragId(orderId); }

    // ---------- Back-Office ----------

    @Transactional(readOnly = true)
    public List<Order> openForBackoffice() {
        return orders.findByStatusInOrderByUpdatedAtDesc(List.of(OrderStatus.EINGEREICHT, OrderStatus.UEBERGEBEN));
    }

    @Transactional
    public Order markHandedOver(UUID orderId, String portalAuftragsnummer, UUID akteur) {
        if (isBlank(portalAuftragsnummer)) throw DomainException.invalid("Portal-Auftragsnummer fehlt.");
        Order o = get(orderId);
        try { o.markHandedOver(portalAuftragsnummer.trim()); }
        catch (IllegalStateException ex) { throw DomainException.conflict(ex.getMessage()); }
        events.publishEvent(new OrderStatusChanged(o.getId(), o.getStatus(), akteur, "Portal-Nr. " + portalAuftragsnummer.trim()));
        return o;
    }

    @Transactional
    public Order decide(UUID orderId, OrderStatus decision, UUID akteur, String bemerkung) {
        Order o = get(orderId);
        try { o.decide(decision); }
        catch (IllegalStateException ex) { throw DomainException.conflict(ex.getMessage()); }
        events.publishEvent(new OrderStatusChanged(o.getId(), o.getStatus(), akteur, bemerkung));
        return o;
    }
}
