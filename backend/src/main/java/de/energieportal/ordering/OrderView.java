package de.energieportal.ordering;

import de.energieportal.ordering.Enums.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Kundensicht auf einen Auftrag; IBAN nur maskiert (Architektur: "IBAN nur maskiert anzeigen"). */
public record OrderView(
        UUID id, OrderStatus status, UUID tariffId, int tariffVersion, String sparte, int jahresverbrauchKwh,
        BigDecimal jahreskostenEur, BigDecimal abschlagEur,
        String anrede, String titel, String vorname, String nachname, String firma, LocalDate geburtsdatum,
        String land, String plz, String ort, String strasse, String hausnummer,
        String telefonFestnetz, String telefonMobil, String fax, String email,
        Zahlungsart zahlungsart, String kontoinhaber, String ibanMaskiert, String bic, String rechnungsadresseAbweichend,
        Wechselart wechselart, LocalDate wunschtermin, String zaehlernummer, String maloId, String meloId,
        String messstellenbetreiber, String vorversorger, String vorversorgerKundennr, LocalDate altvertragGekuendigtZum,
        boolean rechnungPerPost, String unterschriftName, Instant eingereichtAm, String portalAuftragsnummer,
        Instant createdAt, String vertragskennung, Instant entschiedenAm, Instant widerrufBis, boolean widerrufbar,
        Signaturweg signaturweg, boolean erfasstDurchVertrieb, UUID unterschriftDokumentId) {

    public static OrderView of(Order o) {
        return new OrderView(o.getId(), o.getStatus(), o.getTariffId(), o.getTariffVersion(), o.getSparte(),
                o.getJahresverbrauchKwh(), o.getJahreskostenEur(), o.getAbschlagEur(), o.getAnrede(), o.getTitel(),
                o.getVorname(), o.getNachname(), o.getFirma(), o.getGeburtsdatum(), o.getLand(), o.getPlz(), o.getOrt(),
                o.getStrasse(), o.getHausnummer(), o.getTelefonFestnetz(), o.getTelefonMobil(), o.getFax(), o.getEmail(),
                o.getZahlungsart(), o.getKontoinhaber(), Validators.maskIban(o.getIban()), o.getBic(),
                o.getRechnungsadresseAbweichend(), o.getWechselart(), o.getWunschtermin(), o.getZaehlernummer(),
                o.getMaloId(), o.getMeloId(), o.getMessstellenbetreiber(), o.getVorversorger(),
                o.getVorversorgerKundennr(), o.getAltvertragGekuendigtZum(), o.isRechnungPerPost(),
                o.getUnterschriftName(), o.getEingereichtAm(), o.getPortalAuftragsnummer(), o.getCreatedAt(),
                o.getVertragskennung(), o.getEntschiedenAm(), o.widerrufBis(), o.isRevocable(),
                o.getSignaturweg(), o.isErfasstDurchVertrieb(), o.getUnterschriftDokumentId());
    }
}
