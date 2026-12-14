package de.energieportal.handover;

import java.util.UUID;

public final class HandoverEvents {
    private HandoverEvents() {}

    /** Kopierhilfe mit vollständigen Bankdaten wurde geöffnet (Zugriffsprotokoll, Art. 32 DSGVO). */
    public record CopyHelpViewed(UUID handoverId, UUID auftragId, UUID akteur) {}

    public record HandoverCompleted(UUID handoverId, UUID auftragId, String portalAuftragsnummer, UUID akteur) {}
}
