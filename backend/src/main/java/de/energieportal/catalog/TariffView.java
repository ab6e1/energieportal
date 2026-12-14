package de.energieportal.catalog;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Öffentliche Tarifansicht inkl. aller Pflichtangaben und optionaler Preisberechnung. */
public record TariffView(
        UUID id, UUID tarifKey, int version, String distributionName, Kundengruppe kundengruppe, Sparte sparte,
        String tarifname, String lieferantName, String lieferantAnschrift, String lieferantRegistergericht,
        String lieferantRegisterNr, String lieferantKontakt, BigDecimal arbeitspreisCtKwh, BigDecimal grundpreisEurMonat,
        Integer laufzeitMonate, String verlaengerung, String kuendigungsfrist, String preisgarantie,
        String preisanpassung, String bonus, String zahlungsweisen, String haftung, String schlichtungsstelle,
        String wechselHinweis, boolean neueinzugErlaubt, String agbVersion, LocalDate gueltigAb, LocalDate gueltigBis,
        PriceQuote preis) {

    static TariffView of(Tariff t, String distributionName, PriceQuote q) {
        return new TariffView(t.getId(), t.getTarifKey(), t.getVersion(), distributionName, t.getKundengruppe(),
                t.getSparte(), t.getTarifname(), t.getLieferantName(), t.getLieferantAnschrift(),
                t.getLieferantRegistergericht(), t.getLieferantRegisterNr(), t.getLieferantKontakt(),
                t.getArbeitspreisCtKwh(), t.getGrundpreisEurMonat(), t.getLaufzeitMonate(), t.getVerlaengerung(),
                t.getKuendigungsfrist(), t.getPreisgarantie(), t.getPreisanpassung(), t.getBonus(),
                t.getZahlungsweisen(), t.getHaftung(), t.getSchlichtungsstelle(), t.getWechselHinweis(),
                t.isNeueinzugErlaubt(), t.getAgbVersion(), t.getGueltigAb(), t.getGueltigBis(), q);
    }
}
