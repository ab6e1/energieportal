package de.energieportal.meetings;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "teilnehmer", schema = "meetings")
public class Participant {
    @Id private UUID id;
    @JsonIgnore @ManyToOne(optional = false) @JoinColumn(name = "termin_id") private Meeting termin;
    @Column(nullable = false) private String name;
    @Column(nullable = false) private String email;
    @Column(name = "user_id") private UUID userId;
    @JsonIgnore @Column(name = "token_hash") private String tokenHash;
    @Column(nullable = false) private boolean moderator;

    protected Participant() {}

    Participant(Meeting termin, String name, String email, UUID userId, String tokenHash, boolean moderator) {
        this.id = UUID.randomUUID();
        this.termin = termin; this.name = name; this.email = email; this.userId = userId;
        this.tokenHash = tokenHash; this.moderator = moderator;
    }

    void revoke() { tokenHash = null; }

    public UUID getId() { return id; }
    Meeting getTermin() { return termin; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public UUID getUserId() { return userId; }
    public boolean isModerator() { return moderator; }
    public boolean isExtern() { return userId == null; }
}
