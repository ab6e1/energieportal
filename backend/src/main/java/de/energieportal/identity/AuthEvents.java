package de.energieportal.identity;

import java.util.Set;
import java.util.UUID;

/** Sicherheitsrelevante Ereignisse für das Audit-Log. */
public final class AuthEvents {
    private AuthEvents() {}
    public record LoginSucceeded(UUID userId, String ip, boolean mfa) {}
    public record LoginFailed(String email, String ip, boolean locked) {}
    public record MfaEnrolled(UUID userId) {}
    public record PasswordChanged(UUID userId) {}
    public record AccountChanged(UUID userId, UUID akteur, String aenderung, Set<Role> roles) {}
}
