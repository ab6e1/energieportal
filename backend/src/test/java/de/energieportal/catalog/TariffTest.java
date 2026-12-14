package de.energieportal.catalog;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TariffTest {
    static TariffData complete() {
        return new TariffData(UUID.randomUUID(), Kundengruppe.PRIVAT, Sparte.STROM, "T", "L", "A", "AG", "HRB 1", "K",
                new BigDecimal("30.00"), new BigDecimal("10.00"), 12, "v", "k", "g", "p", null, "LASTSCHRIFT,UEBERWEISUNG",
                "h", "s", "w", false, "47,40", "AGB1", LocalDate.now().minusDays(1), null);
    }

    @Test
    void vollstaendigerTarifHatKeineFehlendenPflichtangaben() {
        assertThat(Tariff.draft(UUID.randomUUID(), 1, complete(), UUID.randomUUID()).missingMandatoryFields()).isEmpty();
    }

    @Test
    void nurEineZahlungsweiseIstNichtZulaessig() {
        TariffData d = complete();
        TariffData one = new TariffData(d.distributionId(), d.kundengruppe(), d.sparte(), d.tarifname(), d.lieferantName(),
                d.lieferantAnschrift(), d.lieferantRegistergericht(), d.lieferantRegisterNr(), d.lieferantKontakt(),
                d.arbeitspreisCtKwh(), d.grundpreisEurMonat(), d.laufzeitMonate(), d.verlaengerung(), d.kuendigungsfrist(),
                d.preisgarantie(), d.preisanpassung(), d.bonus(), "LASTSCHRIFT", d.haftung(), null, d.wechselHinweis(),
                false, d.plzPraefixe(), d.agbVersion(), d.gueltigAb(), d.gueltigBis());
        assertThat(Tariff.draft(UUID.randomUUID(), 1, one, UUID.randomUUID()).missingMandatoryFields())
                .contains("Mindestens zwei Zahlungsweisen (§ 41 Abs. 2 EnWG)", "Schlichtungsstelle / Verbraucherservice BNetzA");
    }

    @Test
    void entwurfIstNichtBuchbarUndPlzFilterGreift() {
        Tariff t = Tariff.draft(UUID.randomUUID(), 1, complete(), UUID.randomUUID());
        assertThat(t.isBookableAt(LocalDate.now())).isFalse();
        t.release(UUID.randomUUID());
        assertThat(t.isBookableAt(LocalDate.now())).isTrue();
        assertThat(t.servesPlz("47623")).isTrue();
        assertThat(t.servesPlz("10115")).isFalse();
    }

    @Test
    void preisberechnung() {
        Tariff t = Tariff.draft(UUID.randomUUID(), 1, complete(), UUID.randomUUID());
        PriceQuote q = PriceQuote.of(t, 2500);
        assertThat(q.arbeitskostenEur()).isEqualByComparingTo("750.00");
        assertThat(q.grundkostenEur()).isEqualByComparingTo("120.00");
        assertThat(q.jahreskostenEur()).isEqualByComparingTo("870.00");
        assertThat(q.abschlagEurMonat()).isEqualByComparingTo("73.00"); // 72,50 aufgerundet
    }
}
