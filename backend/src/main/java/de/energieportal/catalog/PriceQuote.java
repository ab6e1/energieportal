package de.energieportal.catalog;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Preisberechnung (brutto): Jahreskosten = Arbeitspreis × Verbrauch + 12 × Grundpreis. */
public record PriceQuote(int jahresverbrauchKwh, BigDecimal arbeitskostenEur, BigDecimal grundkostenEur,
                         BigDecimal jahreskostenEur, BigDecimal abschlagEurMonat) {

    public static PriceQuote of(Tariff t, int kwh) {
        if (kwh <= 0 || kwh > 10_000_000) throw new IllegalArgumentException("Jahresverbrauch ist ungültig.");
        BigDecimal arbeit = t.getArbeitspreisCtKwh().multiply(BigDecimal.valueOf(kwh))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal grund = t.getGrundpreisEurMonat().multiply(BigDecimal.valueOf(12)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal jahr = arbeit.add(grund);
        // Voraussichtlicher Abschlag; verbindlich berechnet ihn der Lieferant (§ 41b Abs. 3 EnWG).
        BigDecimal abschlag = jahr.divide(BigDecimal.valueOf(12), 0, RoundingMode.CEILING).setScale(2);
        return new PriceQuote(kwh, arbeit, grund, jahr, abschlag);
    }
}
