package de.energieportal.communication;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Nachrichtenlog (Architektur: Modul Kommunikation). Jede ausgehende E-Mail wird vor dem Versand gespeichert (Outbox). */
@Entity
@Table(name = "nachricht", schema = "communication")
public class Message {
    public enum Status { OFFEN, GESENDET, FEHLER, PROTOKOLLIERT }

    @Id private UUID id;
    @Column(nullable = false) private String empfaenger;
    @Column(nullable = false) private String betreff;
    @Column(nullable = false) private String text;
    @Column(name = "dokument_id") private UUID dokumentId;
    private String bezug;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Status status;
    private int versuche;
    @Column(name = "letzter_fehler") private String letzterFehler;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "gesendet_am") private Instant gesendetAm;

    protected Message() {}

    Message(String empfaenger, String betreff, String text, UUID dokumentId, String bezug) {
        this.id = UUID.randomUUID();
        this.empfaenger = empfaenger;
        this.betreff = betreff;
        this.text = text;
        this.dokumentId = dokumentId;
        this.bezug = bezug;
        this.status = Status.OFFEN;
        this.createdAt = Instant.now();
    }

    void sent(Status s) { status = s; gesendetAm = Instant.now(); versuche++; letzterFehler = null; }
    void failed(String err, int maxAttempts) {
        versuche++;
        letzterFehler = err == null ? null : err.substring(0, Math.min(err.length(), 1000));
        if (versuche >= maxAttempts) status = Status.FEHLER;
    }

    public UUID getId() { return id; }
    public String getEmpfaenger() { return empfaenger; }
    public String getBetreff() { return betreff; }
    public String getText() { return text; }
    public UUID getDokumentId() { return dokumentId; }
    public String getBezug() { return bezug; }
    public Status getStatus() { return status; }
    public int getVersuche() { return versuche; }
    public String getLetzterFehler() { return letzterFehler; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getGesendetAm() { return gesendetAm; }
}
