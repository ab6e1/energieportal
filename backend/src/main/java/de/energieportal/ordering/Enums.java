package de.energieportal.ordering;

/** Sammelklasse für Auftrags-Aufzählungen. */
public final class Enums {
    private Enums() {}

    /** Zustandsautomat: ENTWURF ("parken") → EINGEREICHT ("erfassen") → UEBERGEBEN → ANGENOMMEN/ABGELEHNT. */
    public enum OrderStatus { ENTWURF, EINGEREICHT, UEBERGEBEN, ANGENOMMEN, ABGELEHNT, WIDERRUFEN, GEKUENDIGT }

    public enum Zahlungsart { LASTSCHRIFT, UEBERWEISUNG }

    /** Wie im Partnerportal: Lieferantenwechsel oder schnellstmöglich; Einzug nur, wenn der Tarif es erlaubt. */
    public enum Wechselart { LIEFERANTENWECHSEL, SCHNELLSTMOEGLICH, EINZUG }

    public enum Signaturweg { ONLINE_CHECKOUT, PORTAL_SIGNATUR, OFFLINE }

    public enum ConsentTyp {
        AGB(true), DATENSCHUTZ(true), WIDERRUFSBELEHRUNG(true),
        VORZEITIGE_BELIEFERUNG(false), KUENDIGUNGSVOLLMACHT(false), SEPA_MANDAT(false),
        RECHNUNG_POST(false), WERBUNG_EMAIL(false), WERBUNG_TELEFON(false);

        public final boolean immerPflicht;
        ConsentTyp(boolean immerPflicht) { this.immerPflicht = immerPflicht; }
    }
}
