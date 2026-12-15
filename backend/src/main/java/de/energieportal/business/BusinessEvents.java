package de.energieportal.business;

import java.math.BigDecimal;
import java.util.UUID;

/** Domain-Events des Moduls Gewerbekunden. */
public final class BusinessEvents {
    private BusinessEvents() {}

    public record InquiryReceived(UUID anfrageId, String firma, String ip) {}

    public record OfferSent(UUID angebotId, String nummer, UUID akteur) {}

    /** Annahme eines Gewerbeangebots; {@code provisionEur} ist die individuell vereinbarte Provision (falls gesetzt). */
    public record OfferAccepted(UUID angebotId, String nummer, UUID distributionId, String sparte, int jahresverbrauchKwh,
                                BigDecimal provisionEur, UUID vermittlerUserId, String weg, String name, String ip) {}
}
