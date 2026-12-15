package de.energieportal.identity;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/users")
class UserAdminController {
    private final IdentityService identity;

    UserAdminController(IdentityService identity) { this.identity = identity; }

    record Row(UUID id, String email, String vorname, String nachname, Set<Role> roles, boolean enabled,
               boolean mfaEnabled, Instant lockedUntil, Instant createdAt) {
        static Row of(UserAccount a) {
            return new Row(a.getId(), a.getEmail(), a.getVorname(), a.getNachname(), a.getRoles(), a.isEnabled(),
                    a.isMfaEnabled(), a.getLockedUntil(), a.getCreatedAt());
        }
    }
    record CreateRequest(@Email @NotBlank String email, @NotBlank @Size(min = 12, max = 128) String initialPasswort,
                         @NotBlank String vorname, @NotBlank String nachname, @NotEmpty Set<Role> roles) {}
    record ChangeRequest(@NotBlank String aktion, Set<Role> roles) {}

    @GetMapping
    List<Row> list() { return identity.allAccounts().stream().map(Row::of).toList(); }

    @PostMapping
    Row create(@Valid @RequestBody CreateRequest r) {
        return Row.of(identity.createByAdmin(identity.currentUser().id(), r.email(), r.initialPasswort(), r.vorname(), r.nachname(), r.roles()));
    }

    @PostMapping("/{id}")
    Row change(@PathVariable UUID id, @Valid @RequestBody ChangeRequest r) {
        return Row.of(identity.adminChange(identity.currentUser().id(), id, r.aktion(), r.roles()));
    }
}
