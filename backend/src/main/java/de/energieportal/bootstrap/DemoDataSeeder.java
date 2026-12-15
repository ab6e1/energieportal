package de.energieportal.bootstrap;

import de.energieportal.catalog.*;
import de.energieportal.distribution.Distribution;
import de.energieportal.distribution.DistributionService;
import de.energieportal.distribution.IntegrationsTyp;
import de.energieportal.identity.CurrentUser;
import de.energieportal.identity.IdentityService;
import de.energieportal.identity.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/**
 * Legt Demo-Konten, die Pilot-Distribution und klar gekennzeichnete BEISPIEL-Tarife an.
 * Die Tarife sind fiktiv (keine echten Preise eines Lieferanten). In Produktion: SEED_DEMO_DATA=false.
 */
@Component
@ConditionalOnProperty(name = "energieportal.seed-demo-data", havingValue = "true")
class DemoDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    static final String DEMO_PASSWORD = "Demo-Zugang-2026!";

    private final IdentityService identity;
    private final DistributionService distributions;
    private final TariffService tariffs;
    private final TransactionTemplate tx;
    private final de.energieportal.commissions.CommissionService commissions;

    DemoDataSeeder(IdentityService identity, DistributionService distributions, TariffService tariffs, TransactionTemplate tx,
                   de.energieportal.commissions.CommissionService commissions) {
        this.commissions = commissions;
        this.identity = identity;
        this.distributions = distributions;
        this.tariffs = tariffs;
        this.tx = tx;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!identity.exists("admin@demo.local")) tx.executeWithoutResult(s -> seed());
        tx.executeWithoutResult(s -> seedCommissionRules());
        log.warn("Demo-Daten angelegt. Passwort aller Demo-Konten: {} – NICHT in Produktion verwenden.", DEMO_PASSWORD);
    }

    private void seed() {
        CurrentUser admin = identity.register("admin@demo.local", DEMO_PASSWORD, "Ada", "Admin", Set.of(Role.ADMIN));
        CurrentUser admin2 = identity.register("freigabe@demo.local", DEMO_PASSWORD, "Frieda", "Freigabe", Set.of(Role.ADMIN));
        identity.register("backoffice@demo.local", DEMO_PASSWORD, "Bernd", "Backoffice", Set.of(Role.BACKOFFICE));
        identity.register("vertrieb@demo.local", DEMO_PASSWORD, "Vera", "Vertrieb", Set.of(Role.VERTRIEB));
        identity.register("kunde@demo.local", DEMO_PASSWORD, "Max", "Mustermann", Set.of(Role.PRIVATKUNDE));

        Distribution pc = distributions.findByName("POWERCOWNT")
                .orElseGet(() -> distributions.create("POWERCOWNT", IntegrationsTyp.ASSISTIERT_MANUELL, null,
                        "Partnerportal (manuelle Übergabe, Pilot)"));

        seedTariff(pc, Sparte.STROM, "Beispiel Strom 12 (Demo)", "29.90", "12.50", true, admin, admin2);
        seedTariff(pc, Sparte.STROM, "Beispiel Strom 24 (Demo)", "28.40", "14.90", false, admin, admin2);
        seedTariff(pc, Sparte.GAS, "Beispiel Gas 12 (Demo)", "9.80", "13.90", false, admin, admin2);
    }

    /** Fiktive Demo-Provisionssätze (die echten Sätze stammen aus dem Vertriebspartnervertrag der Distribution). */
    private void seedCommissionRules() {
        if (!commissions.rules().isEmpty()) return;
        UUID admin = identity.findByEmail("admin@demo.local").orElseThrow().id();
        Distribution pc = distributions.findByName("POWERCOWNT").orElseThrow();
        LocalDate ab = LocalDate.now().withDayOfYear(1);
        commissions.addRule(pc.getId(), "STROM", "PRIVAT", new BigDecimal("40.00"), new BigDecimal("5.00"), ab, admin);
        commissions.addRule(pc.getId(), "GAS", "PRIVAT", new BigDecimal("40.00"), new BigDecimal("2.00"), ab, admin);
        commissions.addRule(pc.getId(), "STROM", "GEWERBE", new BigDecimal("100.00"), new BigDecimal("3.00"), ab, admin);
        commissions.addRule(pc.getId(), "GAS", "GEWERBE", new BigDecimal("100.00"), new BigDecimal("1.00"), ab, admin);
    }

    private void seedTariff(Distribution d, Sparte sparte, String name, String ap, String gp, boolean einzug,
                            CurrentUser creator, CurrentUser approver) {
        TariffData data = new TariffData(d.getId(), Kundengruppe.PRIVAT, sparte, name,
                "Demo-Lieferant GmbH (fiktiv)", "Musterstraße 1, 00000 Musterstadt",
                "Amtsgericht Musterstadt", "HRB 00000", "Tel. 0000 000000, service@demo-lieferant.invalid",
                new BigDecimal(ap), new BigDecimal(gp), 12,
                "Verlängert sich auf unbestimmte Zeit, danach monatlich kündbar.",
                "1 Monat zum Ende der Erstlaufzeit, danach 1 Monat.",
                "Eingeschränkte Preisgarantie 12 Monate (ohne Steuern, Abgaben, Umlagen).",
                "Preisänderungen werden mindestens 1 Monat vorher in Textform mitgeteilt; Sonderkündigungsrecht.",
                null, "LASTSCHRIFT,UEBERWEISUNG",
                "Haftung nach § 18 NAV / § 18 NDAV bzw. AGB des Lieferanten.",
                "Schlichtungsstelle Energie e. V., Friedrichstraße 133, 10117 Berlin; Verbraucherservice der Bundesnetzagentur.",
                "Der Lieferantenwechsel ist unentgeltlich und erfolgt zügig.",
                einzug, "", "AGB-Demo-v1", LocalDate.now().minusDays(1), null);
        Tariff t = tariffs.createDraft(data, creator.id());
        tariffs.release(t.getId(), approver.id());
    }
}
