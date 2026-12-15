package de.energieportal.ordering;

import de.energieportal.ordering.Enums.ConsentTyp;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Versionierte Einwilligung/Erklärung mit Zeitstempel und IP (Architektur: Entität Consent; R9, R10). */
@Entity
@Table(name = "consent", schema = "ordering")
public class Consent {
    @Id private UUID id;
    @Column(name = "auftrag_id", nullable = false) private UUID auftragId;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private ConsentTyp typ;
    @Column(name = "text_version", nullable = false) private String textVersion;
    @Column(nullable = false) private boolean erteilt;
    @Column(nullable = false) private Instant zeitpunkt;
    private String ip;
    /** ONLINE (Checkbox im Portal) oder PAPIER (angekreuzt und unterschrieben, Scan im Dokumentenarchiv). */
    @Column(nullable = false) private String nachweis = "ONLINE";

    protected Consent() {}

    Consent(UUID auftragId, ConsentTyp typ, String textVersion, boolean erteilt, String ip) {
        this.id = UUID.randomUUID();
        this.auftragId = auftragId;
        this.typ = typ;
        this.textVersion = textVersion;
        this.erteilt = erteilt;
        this.zeitpunkt = Instant.now();
        this.ip = ip;
    }

    Consent(UUID auftragId, ConsentTyp typ, String textVersion, boolean erteilt, Instant zeitpunkt, String nachweis) {
        this(auftragId, typ, textVersion, erteilt, null);
        this.zeitpunkt = zeitpunkt;
        this.nachweis = nachweis;
    }

    public ConsentTyp getTyp() { return typ; }
    public String getTextVersion() { return textVersion; }
    public boolean isErteilt() { return erteilt; }
    public Instant getZeitpunkt() { return zeitpunkt; }
    public String getNachweis() { return nachweis; }
}
