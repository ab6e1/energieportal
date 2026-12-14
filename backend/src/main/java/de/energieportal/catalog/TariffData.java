package de.energieportal.catalog;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Bearbeitbare Felder eines Tarifs (Pflichtangaben nach § 41 Abs. 1 EnWG plus Vertriebsfelder). */
public record TariffData(
        UUID distributionId,
        Kundengruppe kundengruppe,
        Sparte sparte,
        String tarifname,
        String lieferantName,
        String lieferantAnschrift,
        String lieferantRegistergericht,
        String lieferantRegisterNr,
        String lieferantKontakt,
        BigDecimal arbeitspreisCtKwh,
        BigDecimal grundpreisEurMonat,
        Integer laufzeitMonate,
        String verlaengerung,
        String kuendigungsfrist,
        String preisgarantie,
        String preisanpassung,
        String bonus,
        String zahlungsweisen,
        String haftung,
        String schlichtungsstelle,
        String wechselHinweis,
        Boolean neueinzugErlaubt,
        String plzPraefixe,
        String agbVersion,
        LocalDate gueltigAb,
        LocalDate gueltigBis) {}
