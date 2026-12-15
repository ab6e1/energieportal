package de.energieportal.identity;

import java.util.Set;
import java.util.UUID;

/** Öffentliche Sicht auf den angemeldeten Benutzer für andere Module. */
public record CurrentUser(UUID id, String email, String vorname, String nachname, Set<Role> roles) implements java.io.Serializable {
    public boolean has(Role role) { return roles.contains(role); }
    public boolean isStaff() { return roles.stream().anyMatch(Role::isStaff); }
}
