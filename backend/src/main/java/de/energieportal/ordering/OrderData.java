package de.energieportal.ordering;

import de.energieportal.ordering.Enums.Wechselart;
import de.energieportal.ordering.Enums.Zahlungsart;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

/** Formularfelder eines Auftrags, gruppiert wie im POWERCOWNT-Partnerportal. */
public record OrderData(
        UUID tariffId,
        Integer jahresverbrauchKwh,
        // Lieferadresse & Vertragspartner
        @Size(max = 20) String anrede, @Size(max = 50) String titel,
        @Size(max = 100) String vorname, @Size(max = 100) String nachname, @Size(max = 200) String firma,
        LocalDate geburtsdatum,
        @Size(max = 2) String land, @Size(max = 5) String plz, @Size(max = 100) String ort,
        @Size(max = 150) String strasse, @Size(max = 20) String hausnummer,
        // Kontaktdaten
        @Size(max = 40) String telefonFestnetz, @Size(max = 40) String telefonMobil, @Size(max = 40) String fax,
        @Size(max = 254) String email,
        // Bankverbindung
        Zahlungsart zahlungsart, @Size(max = 200) String kontoinhaber, @Size(max = 40) String iban,
        @Size(max = 11) String bic, @Size(max = 500) String rechnungsadresseAbweichend,
        // Liefertermin & Vorversorger
        Wechselart wechselart, LocalDate wunschtermin, @Size(max = 50) String zaehlernummer,
        @Size(max = 11) String maloId, @Size(max = 33) String meloId, @Size(max = 200) String messstellenbetreiber,
        @Size(max = 200) String vorversorger, @Size(max = 100) String vorversorgerKundennr,
        LocalDate altvertragGekuendigtZum,
        // Abschluss
        Boolean rechnungPerPost) {}
