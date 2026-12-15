package de.energieportal.meetings;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface MeetingRepository extends JpaRepository<Meeting, UUID> {
    @Query("select distinct m from Meeting m left join m.teilnehmer p where (m.organisatorUserId = :user or p.userId = :user) and m.ende > :ab order by m.beginn")
    List<Meeting> upcomingFor(UUID user, Instant ab);

    @Query("select m from Meeting m where m.ende > :ab order by m.beginn")
    List<Meeting> upcoming(Instant ab);

    List<Meeting> findByAnfrageIdOrderByBeginn(UUID anfrageId);
}

interface ParticipantRepository extends JpaRepository<Participant, UUID> {
    Optional<Participant> findByTokenHash(String tokenHash);
}
