package de.energieportal.documents;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "dokument", schema = "documents")
public class Document {
    /** Bezug: auftragId enthält bei Gewerbe-Dokumenten die Angebots-ID. */
    public enum Typ { AUFTRAGSBESTAETIGUNG, GEWERBE_ANGEBOT, GEWERBE_ANNAHME_UNTERSCHRIEBEN, AUFTRAG_UNTERSCHRIEBEN }

    @Id private UUID id;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Typ typ;
    @Column(name = "auftrag_id") private UUID auftragId;
    @Column(name = "kunde_user_id") private UUID kundeUserId;
    @Column(nullable = false) private String dateiname;
    @Column(nullable = false) private String mime;
    @Column(nullable = false) private String sha256;
    @Column(nullable = false) private int groesse;
    @Basic(fetch = FetchType.LAZY) @Column(nullable = false) private byte[] inhalt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected Document() {}

    Document(Typ typ, UUID auftragId, UUID kundeUserId, String dateiname, String mime, byte[] inhalt, String sha256) {
        this.id = UUID.randomUUID();
        this.typ = typ;
        this.auftragId = auftragId;
        this.kundeUserId = kundeUserId;
        this.dateiname = dateiname;
        this.mime = mime;
        this.inhalt = inhalt;
        this.groesse = inhalt.length;
        this.sha256 = sha256;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public Typ getTyp() { return typ; }
    public UUID getAuftragId() { return auftragId; }
    public UUID getKundeUserId() { return kundeUserId; }
    public String getDateiname() { return dateiname; }
    public String getMime() { return mime; }
    public String getSha256() { return sha256; }
    public int getGroesse() { return groesse; }
    byte[] getInhalt() { return inhalt; }
    public Instant getCreatedAt() { return createdAt; }
}
