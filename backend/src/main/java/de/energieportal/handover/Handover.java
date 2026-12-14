package de.energieportal.handover;

import de.energieportal.distribution.IntegrationsTyp;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Übergabeaufgabe für das Back-Office (assistierte manuelle Übertragung ins Partnerportal). */
@Entity
@Table(name = "uebergabe", schema = "handover")
public class Handover {
    @Id private UUID id;
    @Column(name = "auftrag_id", nullable = false, unique = true) private UUID auftragId;
    @Column(name = "distribution_id", nullable = false) private UUID distributionId;
    @Enumerated(EnumType.STRING) @Column(name = "integrations_typ", nullable = false) private IntegrationsTyp integrationsTyp;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private HandoverStatus status;
    @Column(name = "bearbeiter_user_id") private UUID bearbeiterUserId;
    @Column(name = "portal_auftragsnummer") private String portalAuftragsnummer;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "erledigt_am") private Instant erledigtAm;

    protected Handover() {}

    Handover(UUID auftragId, UUID distributionId, IntegrationsTyp typ) {
        this.id = UUID.randomUUID();
        this.auftragId = auftragId;
        this.distributionId = distributionId;
        this.integrationsTyp = typ;
        this.status = HandoverStatus.OFFEN;
        this.createdAt = Instant.now();
    }

    void claim(UUID user) {
        if (status == HandoverStatus.ERLEDIGT) throw new IllegalStateException("Übergabe ist bereits erledigt.");
        status = HandoverStatus.IN_BEARBEITUNG;
        bearbeiterUserId = user;
    }

    void complete(String portalNr, UUID user) {
        if (status == HandoverStatus.ERLEDIGT) throw new IllegalStateException("Übergabe ist bereits erledigt.");
        status = HandoverStatus.ERLEDIGT;
        bearbeiterUserId = user;
        portalAuftragsnummer = portalNr;
        erledigtAm = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getAuftragId() { return auftragId; }
    public UUID getDistributionId() { return distributionId; }
    public IntegrationsTyp getIntegrationsTyp() { return integrationsTyp; }
    public HandoverStatus getStatus() { return status; }
    public UUID getBearbeiterUserId() { return bearbeiterUserId; }
    public String getPortalAuftragsnummer() { return portalAuftragsnummer; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getErledigtAm() { return erledigtAm; }
}
