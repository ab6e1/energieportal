package de.energieportal.communication;

import java.util.Optional;
import java.util.UUID;

/** Port: liefert Anhänge zu einer Dokument-ID. Implementiert vom Modul documents (Abhängigkeitsumkehr). */
public interface AttachmentProvider {
    record Attachment(String filename, String mime, byte[] content) {}
    Optional<Attachment> load(UUID documentId);
}
