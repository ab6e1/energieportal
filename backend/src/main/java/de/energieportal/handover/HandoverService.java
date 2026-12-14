package de.energieportal.handover;

import de.energieportal.distribution.Distribution;
import de.energieportal.distribution.DistributionService;
import de.energieportal.distribution.IntegrationsTyp;
import de.energieportal.ordering.Events.OrderSubmitted;
import de.energieportal.ordering.Order;
import de.energieportal.ordering.OrderService;
import de.energieportal.shared.DomainException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class HandoverService {
    private static final Logger log = LoggerFactory.getLogger(HandoverService.class);

    private final HandoverRepository repo;
    private final OrderService orders;
    private final DistributionService distributions;
    private final Map<IntegrationsTyp, SupplierGateway> gateways;
    private final ApplicationEventPublisher events;

    HandoverService(HandoverRepository repo, OrderService orders, DistributionService distributions,
                    List<SupplierGateway> gateways, ApplicationEventPublisher events) {
        this.repo = repo;
        this.orders = orders;
        this.distributions = distributions;
        this.gateways = gateways.stream().collect(Collectors.toMap(SupplierGateway::supports, Function.identity()));
        this.events = events;
    }

    /** Asynchron nach Commit, über die Event Publication Registry (Outbox) abgesichert. */
    @ApplicationModuleListener
    void on(OrderSubmitted event) {
        Order order = orders.get(event.orderId());
        Distribution d = distributions.get(order.getDistributionId());
        SupplierGateway gw = gateways.get(d.getIntegrationsTyp());
        if (gw == null) {
            log.warn("Kein Adapter für {} ({}), Fallback auf assistierte manuelle Übergabe", d.getName(), d.getIntegrationsTyp());
            gw = gateways.get(IntegrationsTyp.ASSISTIERT_MANUELL);
        }
        gw.submitOrder(order);
    }

    @Transactional(readOnly = true)
    public List<Handover> all() { return repo.findAllByOrderByCreatedAtDesc(); }

    @Transactional
    public Handover claim(UUID id, UUID user) {
        Handover h = get(id);
        try { h.claim(user); } catch (IllegalStateException e) { throw DomainException.conflict(e.getMessage()); }
        return h;
    }

    @Transactional
    public Handover complete(UUID id, String portalNr, UUID user) {
        Handover h = get(id);
        try { h.complete(portalNr, user); } catch (IllegalStateException e) { throw DomainException.conflict(e.getMessage()); }
        orders.markHandedOver(h.getAuftragId(), portalNr, user);
        events.publishEvent(new HandoverEvents.HandoverCompleted(h.getId(), h.getAuftragId(), portalNr, user));
        return h;
    }

    Handover get(UUID id) { return repo.findById(id).orElseThrow(() -> DomainException.notFound("Übergabe")); }

    // ---------- Kopierhilfe ----------

    public record Field(String label, String wert) {}
    public record Section(String titel, List<Field> felder) {}
    public record CopyHelp(Handover uebergabe, String distribution, String tarifname, List<Section> abschnitte) {}

    /** Felder in Reihenfolge und Gruppierung des POWERCOWNT-Auftragsformulars (Architektur: Feldzuordnung). */
    @Transactional
    public CopyHelp copyHelp(UUID id, UUID user, String tarifname) {
        Handover h = get(id);
        Order o = orders.get(h.getAuftragId());
        events.publishEvent(new HandoverEvents.CopyHelpViewed(h.getId(), o.getId(), user));
        List<Section> s = new ArrayList<>();
        s.add(new Section("Lieferadresse & Vertragspartner/-in", fields(
                "Anrede", o.getAnrede(), "Titel", o.getTitel(), "Vorname", o.getVorname(), "Nachname", o.getNachname(),
                "Firma", o.getFirma(), "Land", o.getLand(), "PLZ", o.getPlz(), "Ort", o.getOrt(),
                "Straße", o.getStrasse(), "Hausnr.", o.getHausnummer(), "Geburtstag", fmt(o.getGeburtsdatum()))));
        s.add(new Section("Kontaktdaten", fields(
                "Festnetz", o.getTelefonFestnetz(), "Fax", o.getFax(), "Mobil", o.getTelefonMobil(), "E-Mail", o.getEmail())));
        s.add(new Section("Bankverbindung", fields(
                "Selbstzahlung", o.getZahlungsart() == null ? null : (o.getZahlungsart().name().equals("UEBERWEISUNG") ? "ja" : "nein"),
                "Kontoinhaber", o.getKontoinhaber(), "IBAN", o.getIban(), "BIC", o.getBic(),
                "Abweichende Rechnungsadresse", o.getRechnungsadresseAbweichend())));
        s.add(new Section("Liefertermin & Vorversorger", fields(
                "Wechselart", o.getWechselart() == null ? null : o.getWechselart().name(),
                "Gew. Lieferdatum", fmt(o.getWunschtermin()), "Zählernummer", o.getZaehlernummer(),
                "MeLo-ID", o.getMeloId(), "Abw. Messstellenbetreiber", o.getMessstellenbetreiber(),
                "MaLo-ID", o.getMaloId(), "Bisherige Kundennummer", o.getVorversorgerKundennr(),
                "Vorversorger", o.getVorversorger(), "Altvertrag gekündigt zum", fmt(o.getAltvertragGekuendigtZum()))));
        Map<String, Boolean> consents = new HashMap<>();
        orders.consentsOf(o.getId()).forEach(c -> consents.put(c.getTyp().name(), c.isErteilt()));
        s.add(new Section("Abschluss", fields(
                "Datum der Unterschrift", o.getUnterschriftAm() == null ? null : fmt(o.getUnterschriftAm().atZone(java.time.ZoneId.of("Europe/Berlin")).toLocalDate()),
                "Unterschrift (Name)", o.getUnterschriftName(),
                "Belieferung vor Ablauf der Widerrufsfrist", yesNo(consents.get("VORZEITIGE_BELIEFERUNG")),
                "Rechnungsversand per Post", o.isRechnungPerPost() ? "ja" : "nein",
                "Jahresverbrauch (kWh)", String.valueOf(o.getJahresverbrauchKwh()))));
        return new CopyHelp(h, distributions.get(h.getDistributionId()).getName(), tarifname, s);
    }

    private static List<Field> fields(String... kv) {
        List<Field> l = new ArrayList<>();
        for (int i = 0; i < kv.length; i += 2) l.add(new Field(kv[i], kv[i + 1] == null ? "" : kv[i + 1]));
        return l;
    }

    private static String fmt(java.time.LocalDate d) {
        return d == null ? null : String.format("%02d.%02d.%d", d.getDayOfMonth(), d.getMonthValue(), d.getYear());
    }

    private static String yesNo(Boolean b) { return Boolean.TRUE.equals(b) ? "ja" : "nein"; }
}
