package de.energieportal.catalog;

import de.energieportal.distribution.DistributionService;
import de.energieportal.shared.DomainException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

/** Öffentliche Fassade des Produktkatalogs. */
@Service
public class TariffService {
    private final TariffRepository repo;
    private final DistributionService distributions;
    private final ApplicationEventPublisher events;

    TariffService(TariffRepository repo, DistributionService distributions, ApplicationEventPublisher events) {
        this.repo = repo;
        this.distributions = distributions;
        this.events = events;
    }

    /** Buchbare Tarife für PLZ/Sparte/Kundengruppe, aufsteigend nach Jahreskosten. */
    @Transactional(readOnly = true)
    public List<TariffView> search(String plz, Sparte sparte, Kundengruppe gruppe, int kwh) {
        if (plz == null || !plz.matches("\\d{5}")) throw DomainException.invalid("Bitte eine gültige Postleitzahl (5 Ziffern) angeben.");
        LocalDate today = LocalDate.now();
        Map<UUID, String> names = new HashMap<>();
        return repo.findByStatusAndSparteAndKundengruppe(TariffStatus.FREIGEGEBEN, sparte, gruppe).stream()
                .filter(t -> t.isBookableAt(today) && t.servesPlz(plz))
                .map(t -> TariffView.of(t, names.computeIfAbsent(t.getDistributionId(), id -> distributions.get(id).getName()),
                        PriceQuote.of(t, kwh)))
                .sorted(Comparator.comparing(v -> v.preis().jahreskostenEur()))
                .toList();
    }

    @Transactional(readOnly = true)
    public TariffView view(UUID id, Integer kwh) {
        Tariff t = get(id);
        return TariffView.of(t, distributions.get(t.getDistributionId()).getName(), kwh == null ? null : PriceQuote.of(t, kwh));
    }

    public Tariff get(UUID id) {
        return repo.findById(id).orElseThrow(() -> DomainException.notFound("Tarif"));
    }

    /** Prüft, ob ein Tarif heute für die PLZ buchbar ist; wirft sonst. */
    public Tariff requireBookable(UUID id, String plz) {
        Tariff t = get(id);
        if (!t.isBookableAt(LocalDate.now())) throw DomainException.invalid("Der Tarif ist derzeit nicht buchbar.");
        if (plz != null && !t.servesPlz(plz)) throw DomainException.invalid("Der Tarif ist für diese Postleitzahl nicht verfügbar.");
        return t;
    }

    // ---- Pflege (Admin), Vier-Augen-Freigabe ----

    @Transactional(readOnly = true)
    public List<Tariff> allForAdmin() { return repo.findAllByOrderByCreatedAtDesc(); }

    @Transactional
    public Tariff createDraft(TariffData data, UUID user) {
        distributions.get(data.distributionId());
        return repo.save(Tariff.draft(UUID.randomUUID(), 1, data, user));
    }

    /** Neue Version eines bestehenden Tarifs als Entwurf (freigegebene Versionen bleiben unverändert). */
    @Transactional
    public Tariff createNewVersion(UUID tariffId, UUID user) {
        Tariff base = get(tariffId);
        return repo.save(Tariff.draft(base.getTarifKey(), repo.maxVersion(base.getTarifKey()) + 1, base.toData(), user));
    }

    @Transactional
    public Tariff updateDraft(UUID id, TariffData data) {
        Tariff t = get(id);
        if (t.getStatus() != TariffStatus.ENTWURF) throw DomainException.conflict("Nur Entwürfe sind änderbar. Bitte neue Version anlegen.");
        distributions.get(data.distributionId());
        t.apply(data);
        return t;
    }

    @Transactional
    public Tariff release(UUID id, UUID approver) {
        Tariff t = get(id);
        if (t.getStatus() != TariffStatus.ENTWURF) throw DomainException.conflict("Tarif ist kein Entwurf.");
        if (t.getErstelltVon().equals(approver))
            throw DomainException.invalid("Vier-Augen-Prinzip: Die Freigabe muss eine andere Person vornehmen als die Erstellung.");
        List<String> missing = t.missingMandatoryFields();
        if (!missing.isEmpty()) throw DomainException.invalid("Pflichtangaben nach § 41 Abs. 1 EnWG fehlen.", missing);
        // Vorherige freigegebene Version archivieren.
        repo.findFirstByTarifKeyAndStatus(t.getTarifKey(), TariffStatus.FREIGEGEBEN).ifPresent(Tariff::archive);
        t.release(approver);
        events.publishEvent(new TariffReleased(t.getId(), t.getTarifKey(), t.getVersion(), t.getErstelltVon(), approver));
        return t;
    }
}
