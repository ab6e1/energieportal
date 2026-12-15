package de.energieportal.declarations;

import java.util.UUID;

public final class DeclarationEvents {
    private DeclarationEvents() {}
    public record DeclarationReceived(UUID id, Declaration.Typ typ, UUID auftragId, String inhalt, String ip) {}
    public record DeclarationProcessed(UUID id, Declaration.Typ typ, Declaration.Status status, UUID akteur, String bemerkung) {}
}
