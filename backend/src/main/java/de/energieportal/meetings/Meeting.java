package de.energieportal.meetings;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Termin (Kundenberatung oder Teammeeting) mit Videoraum auf dem selbst betriebenen Jitsi-Server. */
@Entity
@Table(name = "termin", schema = "meetings")
public class Meeting {
    public enum Typ { KUNDENTERMIN, TEAMMEETING }
    public enum Status { GEPLANT, ABGESAGT }

    @Id private UUID id;
    @Column(nullable = false) private String titel;
    private String beschreibung;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Typ typ;
    @Column(nullable = false) private Instant beginn;
    @Column(nullable = false) private Instant ende;
    @Column(nullable = false) private String raum;
    @Column(name = "organisator_user_id", nullable = false) private UUID organisatorUserId;
    @Column(name = "anfrage_id") private UUID anfrageId;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Status status;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    @OneToMany(mappedBy = "termin", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("name")
    private List<Participant> teilnehmer = new ArrayList<>();

    protected Meeting() {}

    Meeting(String titel, String beschreibung, Typ typ, Instant beginn, Instant ende, String raum, UUID organisator, UUID anfrageId) {
        this.id = UUID.randomUUID();
        this.titel = titel; this.beschreibung = beschreibung; this.typ = typ; this.beginn = beginn; this.ende = ende;
        this.raum = raum; this.organisatorUserId = organisator; this.anfrageId = anfrageId;
        this.status = Status.GEPLANT;
        this.createdAt = Instant.now();
    }

    Participant add(String name, String email, UUID userId, String tokenHash, boolean moderator) {
        Participant p = new Participant(this, name, email, userId, tokenHash, moderator);
        teilnehmer.add(p);
        return p;
    }

    void cancel() {
        if (status == Status.ABGESAGT) throw new IllegalStateException("Termin ist bereits abgesagt.");
        status = Status.ABGESAGT;
        teilnehmer.forEach(Participant::revoke);
    }

    public UUID getId() { return id; }
    public String getTitel() { return titel; }
    public String getBeschreibung() { return beschreibung; }
    public Typ getTyp() { return typ; }
    public Instant getBeginn() { return beginn; }
    public Instant getEnde() { return ende; }
    String getRaum() { return raum; }
    public UUID getOrganisatorUserId() { return organisatorUserId; }
    public UUID getAnfrageId() { return anfrageId; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public List<Participant> getTeilnehmer() { return teilnehmer; }
}
