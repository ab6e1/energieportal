package de.energieportal.meetings;

import de.energieportal.communication.CommunicationService;
import de.energieportal.identity.CurrentUser;
import de.energieportal.identity.IdentityService;
import de.energieportal.identity.Role;
import de.energieportal.shared.DomainException;
import de.energieportal.shared.SecureTokens;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Termine mit Videoraum. Raumnamen sind zufällig (nicht erratbar); Zutritt nur mit signiertem, zeitlich begrenztem
 * JWT (ab 15 Minuten vor Beginn bis 30 Minuten nach Ende). Externe Teilnehmer erhalten einen persönlichen Link.
 */
@Service
public class MeetingService {
    static final Duration VORLAUF = Duration.ofMinutes(15);
    static final Duration NACHLAUF = Duration.ofMinutes(30);
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("EEEE, dd.MM.yyyy 'um' HH:mm 'Uhr'", Locale.GERMANY)
            .withZone(ZoneId.of("Europe/Berlin"));

    private final MeetingRepository meetings;
    private final ParticipantRepository participants;
    private final JitsiTokens jitsi;
    private final IdentityService identity;
    private final CommunicationService communication;
    private final ApplicationEventPublisher events;
    private final String baseUrl;

    MeetingService(MeetingRepository meetings, ParticipantRepository participants, JitsiTokens jitsi, IdentityService identity,
                   CommunicationService communication, ApplicationEventPublisher events,
                   @Value("${energieportal.public-base-url}") String baseUrl) {
        this.meetings = meetings;
        this.participants = participants;
        this.jitsi = jitsi;
        this.identity = identity;
        this.communication = communication;
        this.events = events;
        this.baseUrl = baseUrl;
    }

    public record Invitee(String name, String email) {}

    public record MeetingCreated(UUID terminId, UUID organisator, int teilnehmer) {}

    @Transactional
    public Meeting create(CurrentUser org, String titel, String beschreibung, Meeting.Typ typ, Instant beginn, Instant ende,
                          List<Invitee> invitees, UUID anfrageId) {
        if (!org.isStaff()) throw DomainException.forbidden();
        if (!ende.isAfter(beginn)) throw DomainException.invalid("Das Ende muss nach dem Beginn liegen.");
        if (Duration.between(beginn, ende).compareTo(Duration.ofHours(8)) > 0) throw DomainException.invalid("Ein Termin darf höchstens 8 Stunden dauern.");
        if (ende.isBefore(Instant.now())) throw DomainException.invalid("Der Termin liegt in der Vergangenheit.");
        if (invitees == null || invitees.isEmpty()) throw DomainException.invalid("Bitte mindestens einen Teilnehmer einladen.");
        if (invitees.size() > 50) throw DomainException.invalid("Höchstens 50 Teilnehmer.");

        Meeting m = new Meeting(titel.trim(), blank(beschreibung), typ, beginn, ende, "ep-" + SecureTokens.code("", 20).toLowerCase(Locale.ROOT),
                org.id(), anfrageId);
        m.add(org.vorname() + " " + org.nachname(), org.email(), org.id(), null, true);
        Map<String, String> externalTokens = new HashMap<>();
        Set<String> seen = new HashSet<>(Set.of(org.email().toLowerCase(Locale.ROOT)));
        for (Invitee i : invitees) {
            String email = i.email().trim().toLowerCase(Locale.ROOT);
            if (!seen.add(email)) continue;
            Optional<CurrentUser> user = identity.findByEmail(email);
            if (typ == Meeting.Typ.TEAMMEETING && user.filter(CurrentUser::isStaff).isEmpty())
                throw DomainException.invalid("Teammeetings sind nur für Mitarbeitende: " + email);
            if (user.isPresent()) {
                m.add(user.get().vorname() + " " + user.get().nachname(), email, user.get().id(), null, user.get().isStaff());
            } else {
                String token = SecureTokens.newToken();
                m.add(i.name().trim(), email, null, SecureTokens.hash(token), false);
                externalTokens.put(email, token);
            }
        }
        meetings.save(m);
        for (Participant p : m.getTeilnehmer()) {
            if (p.getUserId() != null && p.getUserId().equals(org.id())) continue;
            String link = p.isExtern() ? baseUrl + "/termin/" + externalTokens.get(p.getEmail()) : baseUrl + "/termine";
            communication.queue(p.getEmail(), "Einladung: " + m.getTitel() + " – " + DT.format(m.getBeginn()),
                    "Guten Tag " + p.getName() + ",\n\n" + org.vorname() + " " + org.nachname() + " lädt Sie zur Videobesprechung ein.\n\n"
                            + "Thema: " + m.getTitel() + "\nBeginn: " + DT.format(m.getBeginn()) + "\nEnde: " + DT.format(m.getEnde())
                            + (m.getBeschreibung() == null ? "" : "\n\n" + m.getBeschreibung())
                            + "\n\nTeilnahme (ab 15 Minuten vor Beginn):\n" + link
                            + (p.isExtern() ? "\n\nDer Link ist persönlich – bitte nicht weitergeben. Sie benötigen nur einen aktuellen Browser mit Kamera und Mikrofon." : "")
                            + "\n\nDie Besprechung läuft über unseren eigenen Videoserver in Deutschland und wird nicht aufgezeichnet.\n\nIhr Energieportal\n",
                    null, "Termin:" + m.getId());
        }
        events.publishEvent(new MeetingCreated(m.getId(), org.id(), m.getTeilnehmer().size()));
        return m;
    }

    @Transactional(readOnly = true)
    public List<Meeting> upcoming(CurrentUser user) {
        Instant ab = Instant.now().minus(NACHLAUF);
        return user.has(Role.ADMIN) ? meetings.upcoming(ab) : meetings.upcomingFor(user.id(), ab);
    }

    @Transactional(readOnly = true)
    public List<Meeting> forInquiry(UUID anfrageId) { return meetings.findByAnfrageIdOrderByBeginn(anfrageId); }

    @Transactional
    public Meeting cancel(UUID id, CurrentUser user) {
        Meeting m = get(id);
        if (!m.getOrganisatorUserId().equals(user.id()) && !user.has(Role.ADMIN)) throw DomainException.forbidden();
        try { m.cancel(); } catch (IllegalStateException e) { throw DomainException.conflict(e.getMessage()); }
        for (Participant p : m.getTeilnehmer()) {
            if (user.id().equals(p.getUserId())) continue;
            communication.queue(p.getEmail(), "Abgesagt: " + m.getTitel() + " – " + DT.format(m.getBeginn()),
                    "Guten Tag " + p.getName() + ",\n\nder Termin „" + m.getTitel() + "“ am " + DT.format(m.getBeginn())
                            + " wurde abgesagt. Der Einladungslink ist nicht mehr gültig.\n\nIhr Energieportal\n", null, "Termin:" + m.getId());
        }
        return m;
    }

    public record Join(String url, Instant gueltigAb, Instant gueltigBis) {}

    /** Beitritt angemeldeter Teilnehmer. */
    @Transactional(readOnly = true)
    public Join join(UUID id, CurrentUser user) {
        Meeting m = get(id);
        Participant p = m.getTeilnehmer().stream().filter(t -> user.id().equals(t.getUserId())).findFirst()
                .orElseGet(() -> {
                    if (!user.has(Role.ADMIN)) throw DomainException.notFound("Termin");
                    return new Participant(m, user.vorname() + " " + user.nachname(), user.email(), user.id(), null, true);
                });
        return join(m, p);
    }

    public record PublicMeeting(String titel, String beschreibung, Instant beginn, Instant ende, String name, Meeting.Status status) {}

    @Transactional(readOnly = true)
    public PublicMeeting byToken(String token) {
        Participant p = byTokenRaw(token);
        Meeting m = p.getTermin();
        return new PublicMeeting(m.getTitel(), m.getBeschreibung(), m.getBeginn(), m.getEnde(), p.getName(), m.getStatus());
    }

    @Transactional(readOnly = true)
    public Join joinByToken(String token) {
        Participant p = byTokenRaw(token);
        return join(p.getTermin(), p);
    }

    private Join join(Meeting m, Participant p) {
        if (m.getStatus() == Meeting.Status.ABGESAGT) throw DomainException.conflict("Der Termin wurde abgesagt.");
        Instant ab = m.getBeginn().minus(VORLAUF), bis = m.getEnde().plus(NACHLAUF), now = Instant.now();
        if (now.isBefore(ab)) throw DomainException.conflict("Der Raum öffnet 15 Minuten vor Beginn (" + DT.format(m.getBeginn()) + ").");
        if (now.isAfter(bis)) throw DomainException.conflict("Der Termin ist beendet.");
        String url = jitsi.joinUrl(m.getRaum(), p.getName(), p.getEmail(), p.getUserId() == null ? p.getId().toString() : p.getUserId().toString(),
                p.isModerator(), ab, bis);
        return new Join(url, ab, bis);
    }

    private Participant byTokenRaw(String token) {
        if (token == null || token.length() < 20 || token.length() > 100) throw DomainException.notFound("Termin");
        return participants.findByTokenHash(SecureTokens.hash(token)).orElseThrow(() -> DomainException.notFound("Termin"));
    }

    Meeting get(UUID id) { return meetings.findById(id).orElseThrow(() -> DomainException.notFound("Termin")); }

    private static String blank(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
