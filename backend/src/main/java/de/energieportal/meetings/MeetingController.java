package de.energieportal.meetings;

import de.energieportal.identity.IdentityService;
import de.energieportal.shared.ClientIp;
import de.energieportal.shared.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
class MeetingController {
    private final MeetingService service;
    private final IdentityService identity;
    private final RateLimiter limiter;

    MeetingController(MeetingService service, IdentityService identity, RateLimiter limiter) {
        this.service = service;
        this.identity = identity;
        this.limiter = limiter;
    }

    record InviteeRequest(@NotBlank @Size(max = 200) String name, @NotBlank @Email @Size(max = 254) String email) {}

    record CreateRequest(@NotBlank @Size(max = 200) String titel, @Size(max = 2000) String beschreibung, @NotNull Meeting.Typ typ,
                         @NotNull Instant beginn, @NotNull Instant ende, @NotEmpty @Size(max = 50) List<@Valid InviteeRequest> teilnehmer,
                         UUID anfrageId) {}

    @PostMapping("/api/meetings")
    ResponseEntity<Meeting> create(@Valid @RequestBody CreateRequest r) {
        return ResponseEntity.status(201).body(service.create(identity.currentUser(), r.titel(), r.beschreibung(), r.typ(), r.beginn(),
                r.ende(), r.teilnehmer().stream().map(i -> new MeetingService.Invitee(i.name(), i.email())).toList(), r.anfrageId()));
    }

    @GetMapping("/api/meetings")
    List<Meeting> upcoming() { return service.upcoming(identity.currentUser()); }

    @GetMapping("/api/vertrieb/anfragen/{id}/termine")
    List<Meeting> forInquiry(@PathVariable UUID id) { return service.forInquiry(id); }

    @PostMapping("/api/meetings/{id}/cancel")
    Meeting cancel(@PathVariable UUID id) { return service.cancel(id, identity.currentUser()); }

    @PostMapping("/api/meetings/{id}/join")
    MeetingService.Join join(@PathVariable UUID id) { return service.join(id, identity.currentUser()); }

    @GetMapping("/api/public/termin/{token}")
    MeetingService.PublicMeeting publicMeeting(@PathVariable String token, HttpServletRequest http) {
        limiter.check("meeting:" + ClientIp.of(http), 60, 3600);
        return service.byToken(token);
    }

    @PostMapping("/api/public/termin/{token}/join")
    MeetingService.Join publicJoin(@PathVariable String token, HttpServletRequest http) {
        limiter.check("meeting:" + ClientIp.of(http), 60, 3600);
        return service.joinByToken(token);
    }
}
