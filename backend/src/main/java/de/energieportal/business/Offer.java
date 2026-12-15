package de.energieportal.business;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Individuelles Angebot für einen Gewerbekunden. Preise sind Nettopreise (zzgl. USt.), wie im B2B-Geschäft üblich.
 * Zustände: ENTWURF → VERSENDET → ANGENOMMEN | ABGELEHNT | ZURUECKGEZOGEN; abgelaufene Angebote können nicht angenommen werden.
 */
@Entity
@Table(name = "angebot", schema = "business")
public class Offer {
    public enum Status { ENTWURF, VERSENDET, ANGENOMMEN, ABGELEHNT, ZURUECKGEZOGEN }
    public enum AnnahmeWeg { ONLINE, OFFLINE }

    @Id private UUID id;
    @Column(name = "anfrage_id", nullable = false) private UUID anfrageId;
    @Column(nullable = false) private String nummer;
    @Column(name = "distribution_id", nullable = false) private UUID distributionId;
    @Column(nullable = false) private String lieferant;
    @Column(nullable = false) private String sparte;
    @Column(name = "jahresverbrauch_kwh", nullable = false) private int jahresverbrauchKwh;
    @Column(name = "arbeitspreis_ct", nullable = false) private BigDecimal arbeitspreisCt;
    @Column(name = "grundpreis_eur_monat", nullable = false) private BigDecimal grundpreisEurMonat;
    @Column(name = "laufzeit_monate", nullable = false) private int laufzeitMonate;
    @Column(name = "preisgarantie_bis") private LocalDate preisgarantieBis;
    @Column(name = "gueltig_bis", nullable = false) private LocalDate gueltigBis;
    private String bemerkung;
    @Column(name = "provision_eur") private BigDecimal provisionEur;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Status status;
    @JsonIgnore @Column(name = "token_hash") private String tokenHash;
    @Column(name = "erstellt_von", nullable = false) private UUID erstelltVon;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "versendet_am") private Instant versendetAm;
    @Column(name = "entschieden_am") private Instant entschiedenAm;
    @Enumerated(EnumType.STRING) @Column(name = "annahme_weg") private AnnahmeWeg annahmeWeg;
    @Column(name = "annahme_name") private String annahmeName;
    @JsonIgnore @Column(name = "annahme_ip") private String annahmeIp;
    @Column(name = "dokument_id") private UUID dokumentId;
    @Column(name = "unterschrift_dokument_id") private UUID unterschriftDokumentId;

    protected Offer() {}

    Offer(UUID anfrageId, String nummer, UUID distributionId, String lieferant, String sparte, int kwh, BigDecimal ap,
          BigDecimal gp, int laufzeit, LocalDate preisgarantieBis, LocalDate gueltigBis, String bemerkung,
          BigDecimal provisionEur, UUID erstelltVon) {
        this.id = UUID.randomUUID();
        this.anfrageId = anfrageId; this.nummer = nummer; this.distributionId = distributionId; this.lieferant = lieferant;
        this.sparte = sparte; this.jahresverbrauchKwh = kwh; this.arbeitspreisCt = ap; this.grundpreisEurMonat = gp;
        this.laufzeitMonate = laufzeit; this.preisgarantieBis = preisgarantieBis; this.gueltigBis = gueltigBis;
        this.bemerkung = bemerkung; this.provisionEur = provisionEur; this.erstelltVon = erstelltVon;
        this.status = Status.ENTWURF;
        this.createdAt = Instant.now();
    }

    /** Netto-Jahreskosten = Arbeitspreis × Verbrauch + 12 × Grundpreis. */
    public BigDecimal getJahreskostenNettoEur() {
        return arbeitspreisCt.multiply(BigDecimal.valueOf(jahresverbrauchKwh)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                .add(grundpreisEurMonat.multiply(BigDecimal.valueOf(12))).setScale(2, RoundingMode.HALF_UP);
    }

    public boolean isExpired() { return LocalDate.now(java.time.ZoneId.of("Europe/Berlin")).isAfter(gueltigBis); }

    void send(String tokenHash, UUID dokumentId) {
        if (status != Status.ENTWURF && status != Status.VERSENDET) throw new IllegalStateException("Angebot ist bereits " + status + ".");
        if (isExpired()) throw new IllegalStateException("Die Gültigkeit des Angebots ist abgelaufen.");
        this.tokenHash = tokenHash;
        this.dokumentId = dokumentId;
        this.status = Status.VERSENDET;
        this.versendetAm = Instant.now();
    }

    void accept(AnnahmeWeg weg, String name, String ip, UUID unterschriftDokumentId) {
        if (status != Status.VERSENDET) throw new IllegalStateException("Nur ein versendetes Angebot kann angenommen werden (Status " + status + ").");
        if (isExpired()) throw new IllegalStateException("Die Annahmefrist ist am " + gueltigBis + " abgelaufen.");
        this.status = Status.ANGENOMMEN;
        this.annahmeWeg = weg; this.annahmeName = name; this.annahmeIp = ip;
        this.unterschriftDokumentId = unterschriftDokumentId;
        this.entschiedenAm = Instant.now();
        this.tokenHash = null; // Link nach Entscheidung entwerten
    }

    void decline() {
        if (status != Status.VERSENDET) throw new IllegalStateException("Angebot ist im Status " + status + ".");
        this.status = Status.ABGELEHNT;
        this.entschiedenAm = Instant.now();
        this.tokenHash = null;
    }

    void withdraw() {
        if (status != Status.ENTWURF && status != Status.VERSENDET) throw new IllegalStateException("Angebot ist im Status " + status + ".");
        this.status = Status.ZURUECKGEZOGEN;
        this.entschiedenAm = Instant.now();
        this.tokenHash = null;
    }

    public UUID getId() { return id; }
    public UUID getAnfrageId() { return anfrageId; }
    public String getNummer() { return nummer; }
    public UUID getDistributionId() { return distributionId; }
    public String getLieferant() { return lieferant; }
    public String getSparte() { return sparte; }
    public int getJahresverbrauchKwh() { return jahresverbrauchKwh; }
    public BigDecimal getArbeitspreisCt() { return arbeitspreisCt; }
    public BigDecimal getGrundpreisEurMonat() { return grundpreisEurMonat; }
    public int getLaufzeitMonate() { return laufzeitMonate; }
    public LocalDate getPreisgarantieBis() { return preisgarantieBis; }
    public LocalDate getGueltigBis() { return gueltigBis; }
    public String getBemerkung() { return bemerkung; }
    public BigDecimal getProvisionEur() { return provisionEur; }
    public Status getStatus() { return status; }
    public UUID getErstelltVon() { return erstelltVon; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getVersendetAm() { return versendetAm; }
    public Instant getEntschiedenAm() { return entschiedenAm; }
    public AnnahmeWeg getAnnahmeWeg() { return annahmeWeg; }
    public String getAnnahmeName() { return annahmeName; }
    public UUID getDokumentId() { return dokumentId; }
    public UUID getUnterschriftDokumentId() { return unterschriftDokumentId; }
    String getTokenHash() { return tokenHash; }
}
