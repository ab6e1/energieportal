package de.energieportal.commissions;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Provisionsanspruch aus einem angenommenen Vertrag. ERWARTET → ABGERECHNET; bei Widerruf STORNIERT
 * (war bereits abgerechnet, wird eine Rückforderung markiert).
 */
@Entity
@Table(name = "provision", schema = "commissions")
public class Commission {
    public enum Quelle { AUFTRAG, ANGEBOT }
    public enum Status { ERWARTET, ABGERECHNET, STORNIERT }

    @Id private UUID id;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Quelle quelle;
    @Column(name = "quelle_id", nullable = false) private UUID quelleId;
    @Column(nullable = false) private String kennung;
    @Column(name = "distribution_id", nullable = false) private UUID distributionId;
    @Column(name = "vermittler_user_id") private UUID vermittlerUserId;
    @Column(nullable = false) private String sparte;
    @Column(nullable = false) private String kundengruppe;
    @Column(name = "jahresverbrauch_kwh", nullable = false) private int jahresverbrauchKwh;
    @Column(name = "betrag_eur", nullable = false) private BigDecimal betragEur;
    @Column(name = "regel_id") private UUID regelId;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Status status;
    @Column(nullable = false) private boolean rueckforderung;
    @Column(name = "entstanden_am", nullable = false) private Instant entstandenAm;
    @Column(name = "storniert_am") private Instant storniertAm;
    @Column(name = "abgerechnet_am") private Instant abgerechnetAm;
    @Column(name = "abrechnung_ref") private String abrechnungRef;

    protected Commission() {}

    Commission(Quelle quelle, UUID quelleId, String kennung, UUID distributionId, UUID vermittler, String sparte,
               String kundengruppe, int kwh, BigDecimal betrag, UUID regelId) {
        this.id = UUID.randomUUID();
        this.quelle = quelle; this.quelleId = quelleId; this.kennung = kennung; this.distributionId = distributionId;
        this.vermittlerUserId = vermittler; this.sparte = sparte; this.kundengruppe = kundengruppe;
        this.jahresverbrauchKwh = kwh; this.betragEur = betrag; this.regelId = regelId;
        this.status = Status.ERWARTET;
        this.entstandenAm = Instant.now();
    }

    void cancel() {
        if (status == Status.STORNIERT) return;
        rueckforderung = status == Status.ABGERECHNET;
        status = Status.STORNIERT;
        storniertAm = Instant.now();
    }

    void settle(String ref) {
        if (status != Status.ERWARTET) throw new IllegalStateException("Provision " + kennung + " ist " + status + ".");
        status = Status.ABGERECHNET;
        abgerechnetAm = Instant.now();
        abrechnungRef = ref;
    }

    public UUID getId() { return id; }
    public Quelle getQuelle() { return quelle; }
    public UUID getQuelleId() { return quelleId; }
    public String getKennung() { return kennung; }
    public UUID getDistributionId() { return distributionId; }
    public UUID getVermittlerUserId() { return vermittlerUserId; }
    public String getSparte() { return sparte; }
    public String getKundengruppe() { return kundengruppe; }
    public int getJahresverbrauchKwh() { return jahresverbrauchKwh; }
    public BigDecimal getBetragEur() { return betragEur; }
    public UUID getRegelId() { return regelId; }
    public Status getStatus() { return status; }
    public boolean isRueckforderung() { return rueckforderung; }
    public Instant getEntstandenAm() { return entstandenAm; }
    public Instant getStorniertAm() { return storniertAm; }
    public Instant getAbgerechnetAm() { return abgerechnetAm; }
    public String getAbrechnungRef() { return abrechnungRef; }
}
