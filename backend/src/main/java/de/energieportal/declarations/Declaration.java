package de.energieportal.declarations;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Eingegangene Kundenerklärung: Widerruf (§ 356a BGB), Kündigung (§ 312k BGB) oder Löschanfrage (Art. 17 DSGVO). */
@Entity
@Table(name = "erklaerung", schema = "declarations")
public class Declaration {
    public enum Typ { WIDERRUF, KUENDIGUNG, LOESCHUNG }
    public enum Kuendigungsart { ORDENTLICH, AUSSERORDENTLICH }
    public enum Status { EINGEGANGEN, WEITERGELEITET, ERLEDIGT }

    @Id private UUID id;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Typ typ;
    @Column(name = "eingang_am", nullable = false) private Instant eingangAm;
    @Column(nullable = false) private String name;
    private String vertragskennung;
    @Column(nullable = false) private String email;
    private String anschrift;
    @Enumerated(EnumType.STRING) private Kuendigungsart kuendigungsart;
    @Column(name = "kuendigung_zum") private LocalDate kuendigungZum;
    private String grund;
    @Column(name = "auftrag_id") private UUID auftragId;
    @Column(name = "kunde_user_id") private UUID kundeUserId;
    private Boolean fristgerecht;
    private String ip;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Status status;
    @Column(name = "bearbeiter_user_id") private UUID bearbeiterUserId;
    @Column(name = "weitergeleitet_am") private Instant weitergeleitetAm;
    @Column(name = "erledigt_am") private Instant erledigtAm;
    private String bemerkung;

    protected Declaration() {}

    Declaration(Typ typ, String name, String vertragskennung, String email, String anschrift, Kuendigungsart art,
                LocalDate zum, String grund, UUID kundeUserId, String ip) {
        this.id = UUID.randomUUID();
        this.typ = typ;
        this.eingangAm = Instant.now();
        this.name = name;
        this.vertragskennung = vertragskennung;
        this.email = email;
        this.anschrift = anschrift;
        this.kuendigungsart = art;
        this.kuendigungZum = zum;
        this.grund = grund;
        this.kundeUserId = kundeUserId;
        this.ip = ip;
        this.status = Status.EINGEGANGEN;
    }

    void match(UUID auftragId, Boolean fristgerecht) { this.auftragId = auftragId; this.fristgerecht = fristgerecht; }

    void forwarded(UUID user, String note) {
        if (status == Status.ERLEDIGT) throw new IllegalStateException("Bereits erledigt.");
        status = Status.WEITERGELEITET; bearbeiterUserId = user; weitergeleitetAm = Instant.now(); appendNote(note);
    }

    void done(UUID user, String note) {
        if (status == Status.ERLEDIGT) throw new IllegalStateException("Bereits erledigt.");
        status = Status.ERLEDIGT; bearbeiterUserId = user; erledigtAm = Instant.now(); appendNote(note);
    }

    private void appendNote(String note) {
        if (note == null || note.isBlank()) return;
        String n = (bemerkung == null ? "" : bemerkung + "\n") + note.trim();
        bemerkung = n.length() > 2000 ? n.substring(n.length() - 2000) : n;
    }

    /** § 41b Abs. 1 EnWG: Kündigung binnen einer Woche nach Zugang in Textform bestätigen (Pflicht des Lieferanten). */
    public Instant bestaetigenBis() { return typ == Typ.KUENDIGUNG ? eingangAm.plus(java.time.Duration.ofDays(7)) : null; }

    String ip() { return ip; }

    public UUID getId() { return id; }
    public Typ getTyp() { return typ; }
    public Instant getEingangAm() { return eingangAm; }
    public String getName() { return name; }
    public String getVertragskennung() { return vertragskennung; }
    public String getEmail() { return email; }
    public String getAnschrift() { return anschrift; }
    public Kuendigungsart getKuendigungsart() { return kuendigungsart; }
    public LocalDate getKuendigungZum() { return kuendigungZum; }
    public String getGrund() { return grund; }
    public UUID getAuftragId() { return auftragId; }
    public UUID getKundeUserId() { return kundeUserId; }
    public Boolean getFristgerecht() { return fristgerecht; }
    public Status getStatus() { return status; }
    public UUID getBearbeiterUserId() { return bearbeiterUserId; }
    public Instant getWeitergeleitetAm() { return weitergeleitetAm; }
    public Instant getErledigtAm() { return erledigtAm; }
    public String getBemerkung() { return bemerkung; }
}
