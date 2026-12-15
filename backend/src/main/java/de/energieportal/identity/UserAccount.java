package de.energieportal.identity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Entity
@Table(name = "user_account", schema = "identity")
public class UserAccount {
    @Id private UUID id;
    @Column(nullable = false, unique = true) private String email;
    @Column(name = "password_hash", nullable = false) private String passwordHash;
    @Column(nullable = false) private String vorname;
    @Column(nullable = false) private String nachname;
    @Column(nullable = false) private String roles;
    private boolean enabled = true;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "failed_logins", nullable = false) private int failedLogins;
    @Column(name = "locked_until") private Instant lockedUntil;
    @Column(name = "mfa_secret_enc") private String mfaSecretEnc;
    @Column(name = "mfa_enabled", nullable = false) private boolean mfaEnabled;
    @Column(name = "mfa_last_step") private Long mfaLastStep;
    @Column(name = "password_changed_at") private Instant passwordChangedAt;
    /** false: vom Vertrieb angelegtes Kundenkonto, das der Kunde über die Einladung noch nicht übernommen hat. */
    @Column(nullable = false) private boolean aktiviert = true;

    protected UserAccount() {}

    public UserAccount(String email, String passwordHash, String vorname, String nachname, Set<Role> roles) {
        this.id = UUID.randomUUID();
        this.email = email.toLowerCase(Locale.ROOT).trim();
        this.passwordHash = passwordHash;
        this.vorname = vorname;
        this.nachname = nachname;
        setRoles(roles);
        this.createdAt = Instant.now();
        this.passwordChangedAt = this.createdAt;
    }

    void setRoles(Set<Role> roles) {
        if (roles == null || roles.isEmpty()) throw new IllegalArgumentException("Mindestens eine Rolle erforderlich.");
        this.roles = roles.stream().map(Enum::name).sorted().collect(Collectors.joining(","));
    }

    /** Registriert einen Fehlversuch; sperrt nach {@code max} Fehlversuchen für {@code lockMinutes}. Liefert true bei Sperre. */
    boolean registerFailure(int max, int lockMinutes) {
        failedLogins++;
        if (failedLogins >= max) {
            lockedUntil = Instant.now().plusSeconds(lockMinutes * 60L);
            failedLogins = 0;
            return true;
        }
        return false;
    }

    void registerSuccess() { failedLogins = 0; lockedUntil = null; }
    void unlock() { failedLogins = 0; lockedUntil = null; }
    boolean isLocked() { return lockedUntil != null && lockedUntil.isAfter(Instant.now()); }
    void setEnabled(boolean enabled) { this.enabled = enabled; }
    void changePassword(String hash) { this.passwordHash = hash; this.passwordChangedAt = Instant.now(); }
    void activate() { this.aktiviert = true; }
    void markInvited() { this.aktiviert = false; }
    public boolean isAktiviert() { return aktiviert; }

    void enableMfa(String secretEnc) { this.mfaSecretEnc = secretEnc; this.mfaEnabled = true; this.mfaLastStep = null; }
    void resetMfa() { this.mfaSecretEnc = null; this.mfaEnabled = false; this.mfaLastStep = null; }

    /** Schutz vor Wiederverwendung eines TOTP-Codes: jeder Zeitschritt nur einmal (RFC 6238, Abschnitt 5.2). */
    boolean acceptMfaStep(long step) {
        if (mfaLastStep != null && step <= mfaLastStep) return false;
        mfaLastStep = step;
        return true;
    }

    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getVorname() { return vorname; }
    public String getNachname() { return nachname; }
    public boolean isEnabled() { return enabled; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLockedUntil() { return lockedUntil; }
    public boolean isMfaEnabled() { return mfaEnabled; }
    String getMfaSecretEnc() { return mfaSecretEnc; }
    public Set<Role> getRoles() {
        return Arrays.stream(roles.split(",")).filter(s -> !s.isBlank()).map(Role::valueOf)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(Role.class)));
    }
    public boolean isStaff() { return getRoles().stream().anyMatch(Role::isStaff); }
}
