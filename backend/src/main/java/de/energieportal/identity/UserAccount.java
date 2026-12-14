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

    protected UserAccount() {}

    public UserAccount(String email, String passwordHash, String vorname, String nachname, Set<Role> roles) {
        this.id = UUID.randomUUID();
        this.email = email.toLowerCase(Locale.ROOT).trim();
        this.passwordHash = passwordHash;
        this.vorname = vorname;
        this.nachname = nachname;
        this.roles = roles.stream().map(Enum::name).sorted().collect(Collectors.joining(","));
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getVorname() { return vorname; }
    public String getNachname() { return nachname; }
    public boolean isEnabled() { return enabled; }
    public Set<Role> getRoles() {
        return Arrays.stream(roles.split(",")).filter(s -> !s.isBlank()).map(Role::valueOf)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(Role.class)));
    }
}
