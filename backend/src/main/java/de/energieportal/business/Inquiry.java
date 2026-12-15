package de.energieportal.business;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Anfrage eines Gewerbekunden; Ausgangspunkt für Termin und individuelles Angebot. */
@Entity
@Table(name = "anfrage", schema = "business")
public class Inquiry {
    public enum Status { NEU, IN_BEARBEITUNG, ANGEBOT_VERSENDET, GEWONNEN, VERLOREN }

    @Id private UUID id;
    @Column(nullable = false) private String firma;
    @Column(nullable = false) private String ansprechpartner;
    @Column(nullable = false) private String email;
    private String telefon;
    @Column(nullable = false) private String plz;
    private String ort;
    @Column(name = "strom_kwh") private Integer stromKwh;
    @Column(name = "gas_kwh") private Integer gasKwh;
    @Column(nullable = false) private int abnahmestellen;
    private String nachricht;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Status status;
    @Column(name = "zugewiesen_user_id") private UUID zugewiesenUserId;
    @Column(name = "datenschutz_version", nullable = false) private String datenschutzVersion;
    private String ip;
    @Column(name = "eingang_am", nullable = false) private Instant eingangAm;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected Inquiry() {}

    Inquiry(String firma, String ansprechpartner, String email, String telefon, String plz, String ort,
            Integer stromKwh, Integer gasKwh, int abnahmestellen, String nachricht, String dsVersion, String ip) {
        this.id = UUID.randomUUID();
        this.firma = firma; this.ansprechpartner = ansprechpartner; this.email = email; this.telefon = telefon;
        this.plz = plz; this.ort = ort; this.stromKwh = stromKwh; this.gasKwh = gasKwh;
        this.abnahmestellen = abnahmestellen; this.nachricht = nachricht;
        this.datenschutzVersion = dsVersion; this.ip = ip;
        this.status = Status.NEU;
        this.eingangAm = this.updatedAt = Instant.now();
    }

    void assign(UUID user) {
        this.zugewiesenUserId = user;
        if (status == Status.NEU) status = Status.IN_BEARBEITUNG;
        updatedAt = Instant.now();
    }

    void status(Status s) { this.status = s; this.updatedAt = Instant.now(); }

    public UUID getId() { return id; }
    public String getFirma() { return firma; }
    public String getAnsprechpartner() { return ansprechpartner; }
    public String getEmail() { return email; }
    public String getTelefon() { return telefon; }
    public String getPlz() { return plz; }
    public String getOrt() { return ort; }
    public Integer getStromKwh() { return stromKwh; }
    public Integer getGasKwh() { return gasKwh; }
    public int getAbnahmestellen() { return abnahmestellen; }
    public String getNachricht() { return nachricht; }
    public Status getStatus() { return status; }
    public UUID getZugewiesenUserId() { return zugewiesenUserId; }
    public String getDatenschutzVersion() { return datenschutzVersion; }
    public Instant getEingangAm() { return eingangAm; }
    public Instant getUpdatedAt() { return updatedAt; }
}
