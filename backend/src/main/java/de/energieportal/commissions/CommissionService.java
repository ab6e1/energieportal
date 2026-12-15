package de.energieportal.commissions;

import de.energieportal.business.BusinessEvents.OfferAccepted;
import de.energieportal.distribution.DistributionService;
import de.energieportal.identity.CurrentUser;
import de.energieportal.identity.IdentityService;
import de.energieportal.identity.Role;
import de.energieportal.ordering.Enums.OrderStatus;
import de.energieportal.ordering.Events.OrderStatusChanged;
import de.energieportal.ordering.Order;
import de.energieportal.ordering.OrderService;
import de.energieportal.shared.DomainException;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/**
 * Provisionsübersicht. Ansprüche entstehen mit der Annahme durch den Lieferanten (Privatkunden) bzw. der Annahme des
 * Gewerbeangebots; ein Widerruf storniert sie. Berechnung über die zum Annahmetag gültige Regel, bei Gewerbeangeboten
 * vorrangig über die im Angebot vereinbarte Provision.
 */
@Service
public class CommissionService {
    private static final ZoneId ZONE = ZoneId.of("Europe/Berlin");

    private final CommissionRepository commissions;
    private final CommissionRuleRepository rules;
    private final OrderService orders;
    private final DistributionService distributions;
    private final IdentityService identity;

    CommissionService(CommissionRepository commissions, CommissionRuleRepository rules, OrderService orders,
                      DistributionService distributions, IdentityService identity) {
        this.commissions = commissions;
        this.rules = rules;
        this.orders = orders;
        this.distributions = distributions;
        this.identity = identity;
    }

    @ApplicationModuleListener
    void on(OrderStatusChanged e) {
        if (e.neu() == OrderStatus.ANGENOMMEN) {
            if (commissions.findByQuelleAndQuelleId(Commission.Quelle.AUFTRAG, e.orderId()).isPresent()) return; // idempotent
            Order o = orders.get(e.orderId());
            // Online-Direktabschluss durch den Kunden: kein persönlicher Vermittler (Provision der Firma).
            UUID vermittler = o.getErfasstVonUserId().equals(o.getKundeUserId()) ? null : o.getErfasstVonUserId();
            Optional<CommissionRule> r = rule(o.getDistributionId(), o.getSparte(), "PRIVAT");
            commissions.save(new Commission(Commission.Quelle.AUFTRAG, o.getId(), o.getVertragskennung(), o.getDistributionId(),
                    vermittler, o.getSparte(), "PRIVAT", o.getJahresverbrauchKwh(),
                    r.map(x -> x.amountFor(o.getJahresverbrauchKwh())).orElse(BigDecimal.ZERO.setScale(2)), r.map(CommissionRule::getId).orElse(null)));
        } else if (e.neu() == OrderStatus.WIDERRUFEN) {
            commissions.findByQuelleAndQuelleId(Commission.Quelle.AUFTRAG, e.orderId()).ifPresent(Commission::cancel);
        }
    }

    @ApplicationModuleListener
    void on(OfferAccepted e) {
        if (commissions.findByQuelleAndQuelleId(Commission.Quelle.ANGEBOT, e.angebotId()).isPresent()) return;
        Optional<CommissionRule> r = e.provisionEur() != null ? Optional.empty() : rule(e.distributionId(), e.sparte(), "GEWERBE");
        BigDecimal betrag = e.provisionEur() != null ? e.provisionEur().setScale(2)
                : r.map(x -> x.amountFor(e.jahresverbrauchKwh())).orElse(BigDecimal.ZERO.setScale(2));
        commissions.save(new Commission(Commission.Quelle.ANGEBOT, e.angebotId(), e.nummer(), e.distributionId(), e.vermittlerUserId(),
                e.sparte(), "GEWERBE", e.jahresverbrauchKwh(), betrag, r.map(CommissionRule::getId).orElse(null)));
    }

    private Optional<CommissionRule> rule(UUID distributionId, String sparte, String gruppe) {
        return rules.findFirstByDistributionIdAndSparteAndKundengruppeAndGueltigAbLessThanEqualOrderByGueltigAbDescCreatedAtDesc(
                distributionId, sparte, gruppe, LocalDate.now(ZONE));
    }

    // ---------- Übersicht ----------

    public record Row(Commission provision, String vermittler, String distribution, boolean ohneRegel) {}
    public record Summe(BigDecimal erwartet, BigDecimal abgerechnet, BigDecimal storniert, BigDecimal rueckforderungen, long anzahl) {}
    public record Monat(String monat, BigDecimal betrag, long anzahl) {}
    public record Overview(LocalDate von, LocalDate bis, Summe summe, List<Monat> monate, List<Row> positionen) {}

    @Transactional(readOnly = true)
    public Overview overview(CurrentUser user, LocalDate von, LocalDate bis) {
        if (!user.has(Role.VERTRIEB) && !user.has(Role.ADMIN)) throw DomainException.forbidden();
        LocalDate v = von != null ? von : LocalDate.now(ZONE).withDayOfYear(1);
        LocalDate b = bis != null ? bis : LocalDate.now(ZONE);
        if (b.isBefore(v)) throw DomainException.invalid("Das Ende liegt vor dem Beginn.");
        Instant from = v.atStartOfDay(ZONE).toInstant(), to = b.plusDays(1).atStartOfDay(ZONE).toInstant();
        List<Commission> list = user.has(Role.ADMIN)
                ? commissions.findByEntstandenAmBetweenOrderByEntstandenAmDesc(from, to)
                : commissions.findByVermittlerUserIdAndEntstandenAmBetweenOrderByEntstandenAmDesc(user.id(), from, to);

        Map<UUID, String> names = new HashMap<>();
        Map<UUID, String> dists = new HashMap<>();
        List<Row> rows = list.stream().map(c -> new Row(c,
                c.getVermittlerUserId() == null ? "Online-Direktabschluss"
                        : names.computeIfAbsent(c.getVermittlerUserId(), id -> identity.findById(id).map(u -> u.vorname() + " " + u.nachname()).orElse("unbekannt")),
                dists.computeIfAbsent(c.getDistributionId(), id -> distributions.get(id).getName()),
                c.getRegelId() == null && c.getQuelle() == Commission.Quelle.AUFTRAG)).toList();

        BigDecimal erw = sum(list, Commission.Status.ERWARTET), abg = sum(list, Commission.Status.ABGERECHNET);
        BigDecimal sto = sum(list, Commission.Status.STORNIERT);
        BigDecimal rf = list.stream().filter(Commission::isRueckforderung).map(Commission::getBetragEur).reduce(BigDecimal.ZERO, BigDecimal::add);
        TreeMap<String, BigDecimal[]> m = new TreeMap<>(Comparator.reverseOrder());
        for (Commission c : list) {
            if (c.getStatus() == Commission.Status.STORNIERT) continue;
            String key = YearMonth.from(c.getEntstandenAm().atZone(ZONE)).toString();
            BigDecimal[] acc = m.computeIfAbsent(key, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            acc[0] = acc[0].add(c.getBetragEur());
            acc[1] = acc[1].add(BigDecimal.ONE);
        }
        List<Monat> monate = m.entrySet().stream().map(x -> new Monat(x.getKey(), x.getValue()[0], x.getValue()[1].longValue())).toList();
        return new Overview(v, b, new Summe(erw, abg, sto, rf, list.size()), monate, rows);
    }

    /** CSV (Semikolon, deutsches Zahlenformat) für die Abrechnung mit der Distribution. */
    @Transactional(readOnly = true)
    public String csv(CurrentUser user, LocalDate von, LocalDate bis) {
        Overview o = overview(user, von, bis);
        StringBuilder sb = new StringBuilder("﻿Datum;Kennung;Quelle;Distribution;Vermittler;Sparte;Kundengruppe;Verbrauch kWh;Betrag EUR;Status;Abrechnung\n");
        for (Row r : o.positionen()) {
            Commission c = r.provision();
            sb.append(LocalDate.ofInstant(c.getEntstandenAm(), ZONE)).append(';').append(csvCell(c.getKennung())).append(';').append(c.getQuelle())
                    .append(';').append(csvCell(r.distribution())).append(';').append(csvCell(r.vermittler())).append(';').append(c.getSparte())
                    .append(';').append(c.getKundengruppe()).append(';').append(c.getJahresverbrauchKwh()).append(';')
                    .append(c.getBetragEur().toPlainString().replace('.', ',')).append(';').append(c.getStatus())
                    .append(c.isRueckforderung() ? " (Rückforderung)" : "").append(';').append(csvCell(c.getAbrechnungRef())).append('\n');
        }
        return sb.toString();
    }

    // ---------- Admin ----------

    @Transactional(readOnly = true)
    public List<CommissionRule> rules() { return rules.findAllByOrderByGueltigAbDesc(); }

    @Transactional
    public CommissionRule addRule(UUID distributionId, String sparte, String gruppe, BigDecimal fix, BigDecimal proMwh, LocalDate ab, UUID admin) {
        distributions.get(distributionId);
        if (!Set.of("STROM", "GAS").contains(sparte) || !Set.of("PRIVAT", "GEWERBE").contains(gruppe))
            throw DomainException.invalid("Ungültige Sparte oder Kundengruppe.");
        if (fix.signum() < 0 || proMwh.signum() < 0) throw DomainException.invalid("Beträge dürfen nicht negativ sein.");
        return rules.save(new CommissionRule(distributionId, sparte, gruppe, fix, proMwh, ab, admin));
    }

    @Transactional
    public int settle(List<UUID> ids, String referenz) {
        if (referenz == null || referenz.isBlank()) throw DomainException.invalid("Bitte eine Abrechnungsreferenz angeben.");
        List<Commission> list = commissions.findAllById(ids);
        if (list.size() != new HashSet<>(ids).size()) throw DomainException.notFound("Provision");
        try { list.forEach(c -> c.settle(referenz.trim())); } catch (IllegalStateException e) { throw DomainException.conflict(e.getMessage()); }
        return list.size();
    }

    private static BigDecimal sum(List<Commission> l, Commission.Status s) {
        return l.stream().filter(c -> c.getStatus() == s).map(Commission::getBetragEur).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Schutz gegen CSV-/Formel-Injection beim Öffnen in Tabellenkalkulationen (OWASP). */
    public static String csvCell(String s) {
        if (s == null) return "";
        String v = s.replace("\"", "\"\"");
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) v = "'" + v;
        return v.contains(";") || v.contains("\n") || v.contains("\"") ? "\"" + v + "\"" : v;
    }
}
