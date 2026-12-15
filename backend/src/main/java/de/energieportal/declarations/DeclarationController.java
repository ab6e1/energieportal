package de.energieportal.declarations;

import de.energieportal.declarations.Declaration.Kuendigungsart;
import de.energieportal.identity.IdentityService;
import de.energieportal.shared.ClientIp;
import de.energieportal.shared.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Öffentliche Widerrufs- und Kündigungsfunktion: ohne Anmeldung erreichbar (vgl. KG Berlin, 18.11.2025, 5 UKl 10/25). */
@RestController
class DeclarationController {
    private final DeclarationService service;
    private final IdentityService identity;
    private final RateLimiter limiter;

    DeclarationController(DeclarationService service, IdentityService identity, RateLimiter limiter) {
        this.service = service;
        this.identity = identity;
        this.limiter = limiter;
    }

    record RevokeRequest(@NotBlank @Size(max = 200) String name, @NotBlank @Size(max = 100) String vertragskennung,
                         @NotBlank @Email @Size(max = 254) String email) {}

    record TerminateRequest(@NotBlank @Size(max = 200) String name, @Size(max = 100) String vertragskennung,
                            @Size(max = 400) String anschrift, @NotBlank @Email @Size(max = 254) String email,
                            @NotNull Kuendigungsart kuendigungsart, LocalDate kuendigungZum, @Size(max = 2000) String grund) {}

    record DeletionRequest(@Size(max = 2000) String grund) {}

    @PostMapping("/api/public/widerruf")
    ResponseEntity<DeclarationService.Receipt> revoke(@Valid @RequestBody RevokeRequest r, HttpServletRequest http) {
        String ip = ClientIp.of(http);
        limiter.check("decl:" + ip, 10, 3600);
        return ResponseEntity.status(201).body(service.revoke(r.name(), r.vertragskennung(), r.email(), identity.findCurrentUser(), ip));
    }

    @PostMapping("/api/public/kuendigung")
    ResponseEntity<DeclarationService.Receipt> terminate(@Valid @RequestBody TerminateRequest r, HttpServletRequest http) {
        String ip = ClientIp.of(http);
        limiter.check("decl:" + ip, 10, 3600);
        if ((r.vertragskennung() == null || r.vertragskennung().isBlank()) && (r.anschrift() == null || r.anschrift().isBlank()))
            throw de.energieportal.shared.DomainException.invalid("Bitte Vertragskennung oder Lieferanschrift angeben, damit wir den Vertrag zuordnen können.");
        return ResponseEntity.status(201).body(service.terminate(r.name(), r.vertragskennung(), r.anschrift(), r.email(),
                r.kuendigungsart(), r.kuendigungZum(), r.grund(), identity.findCurrentUser(), ip));
    }

    @PostMapping("/api/me/deletion-request")
    ResponseEntity<DeclarationService.Receipt> deletion(@Valid @RequestBody DeletionRequest r, HttpServletRequest http) {
        return ResponseEntity.status(201).body(service.requestDeletion(identity.currentUser(), r.grund(), ClientIp.of(http)));
    }

    @GetMapping("/api/me/declarations")
    List<Declaration> mine() { return service.mine(identity.currentUser()); }

    // ---------- Back-Office ----------

    record Row(Declaration erklaerung, java.time.Instant bestaetigenBis) {}
    record AssignRequest(@NotBlank String vertragskennung) {}
    record ProcessRequest(@Size(max = 1000) String bemerkung, LocalDate wirksamZum) {}

    @GetMapping("/api/backoffice/declarations")
    List<Row> all() { return service.all().stream().map(d -> new Row(d, d.bestaetigenBis())).toList(); }

    @PostMapping("/api/backoffice/declarations/{id}/assign")
    Declaration assign(@PathVariable UUID id, @Valid @RequestBody AssignRequest r) { return service.assignOrder(id, r.vertragskennung()); }

    @PostMapping("/api/backoffice/declarations/{id}/forwarded")
    Declaration forwarded(@PathVariable UUID id, @RequestBody ProcessRequest r) {
        return service.forwarded(id, identity.currentUser().id(), r.bemerkung());
    }

    @PostMapping("/api/backoffice/declarations/{id}/done")
    Declaration done(@PathVariable UUID id, @RequestBody ProcessRequest r) {
        return service.done(id, identity.currentUser().id(), r.bemerkung(), r.wirksamZum());
    }
}
