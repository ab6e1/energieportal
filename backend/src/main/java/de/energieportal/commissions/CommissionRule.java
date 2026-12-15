package de.energieportal.commissions;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Provisionsregel je Distribution, Sparte und Kundengruppe: Fixbetrag + Betrag je MWh Jahresverbrauch. */
@Entity
@Table(name = "regel", schema = "commissions")
public class CommissionRule {
    @Id private UUID id;
    @Column(name = "distribution_id", nullable = false) private UUID distributionId;
    @Column(nullable = false) private String sparte;
    @Column(nullable = false) private String kundengruppe;
    @Column(name = "fix_eur", nullable = false) private BigDecimal fixEur;
    @Column(name = "pro_mwh_eur", nullable = false) private BigDecimal proMwhEur;
    @Column(name = "gueltig_ab", nullable = false) private LocalDate gueltigAb;
    @Column(name = "erstellt_von", nullable = false) private UUID erstelltVon;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected CommissionRule() {}

    CommissionRule(UUID distributionId, String sparte, String kundengruppe, BigDecimal fixEur, BigDecimal proMwhEur,
                   LocalDate gueltigAb, UUID erstelltVon) {
        this.id = UUID.randomUUID();
        this.distributionId = distributionId; this.sparte = sparte; this.kundengruppe = kundengruppe;
        this.fixEur = fixEur; this.proMwhEur = proMwhEur; this.gueltigAb = gueltigAb; this.erstelltVon = erstelltVon;
        this.createdAt = Instant.now();
    }

    BigDecimal amountFor(int kwh) {
        return fixEur.add(proMwhEur.multiply(BigDecimal.valueOf(kwh)).divide(BigDecimal.valueOf(1000), 2, RoundingMode.HALF_UP))
                .setScale(2, RoundingMode.HALF_UP);
    }

    public UUID getId() { return id; }
    public UUID getDistributionId() { return distributionId; }
    public String getSparte() { return sparte; }
    public String getKundengruppe() { return kundengruppe; }
    public BigDecimal getFixEur() { return fixEur; }
    public BigDecimal getProMwhEur() { return proMwhEur; }
    public LocalDate getGueltigAb() { return gueltigAb; }
    public Instant getCreatedAt() { return createdAt; }
}
