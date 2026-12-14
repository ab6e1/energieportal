package de.energieportal.distribution;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "distribution", schema = "distribution")
public class Distribution {
    @Id private UUID id;
    @Column(nullable = false, unique = true) private String name;
    @Enumerated(EnumType.STRING) @Column(name = "integrations_typ", nullable = false) private IntegrationsTyp integrationsTyp;
    @Column(name = "glaeubiger_id") private String glaeubigerId;
    private String ansprechpartner;
    private boolean aktiv = true;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected Distribution() {}

    public Distribution(String name, IntegrationsTyp typ, String glaeubigerId, String ansprechpartner) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.integrationsTyp = typ;
        this.glaeubigerId = glaeubigerId;
        this.ansprechpartner = ansprechpartner;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public IntegrationsTyp getIntegrationsTyp() { return integrationsTyp; }
    public String getGlaeubigerId() { return glaeubigerId; }
    public String getAnsprechpartner() { return ansprechpartner; }
    public boolean isAktiv() { return aktiv; }
}
