package de.energieportal.identity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Einmal-Token für "Passwort vergessen" (1 h) und Kundeneinladung (7 Tage). Gespeichert wird nur der Hash. */
@Entity
@Table(name = "passwort_token", schema = "identity")
class PasswordToken {
    enum Zweck { RESET, EINLADUNG }

    @Id @Column(name = "token_hash") private String tokenHash;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Zweck zweck;
    @Column(name = "gueltig_bis", nullable = false) private Instant gueltigBis;
    @Column(name = "genutzt_am") private Instant genutztAm;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected PasswordToken() {}

    PasswordToken(String tokenHash, UUID userId, Zweck zweck, Instant gueltigBis) {
        this.tokenHash = tokenHash; this.userId = userId; this.zweck = zweck; this.gueltigBis = gueltigBis;
        this.createdAt = Instant.now();
    }

    boolean usable() { return genutztAm == null && Instant.now().isBefore(gueltigBis); }
    void use() { genutztAm = Instant.now(); }
    UUID getUserId() { return userId; }
    Zweck getZweck() { return zweck; }
}
