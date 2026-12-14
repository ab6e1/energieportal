package de.energieportal.identity;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** Öffentliche Fassade des Moduls Identity. */
@Service
public class IdentityService implements UserDetailsService {
    private final UserAccountRepository repo;
    private final PasswordEncoder encoder;

    IdentityService(UserAccountRepository repo, PasswordEncoder encoder) {
        this.repo = repo;
        this.encoder = encoder;
    }

    @Override
    public PortalUserDetails loadUserByUsername(String email) {
        return repo.findByEmail(email.toLowerCase(Locale.ROOT).trim())
                .map(PortalUserDetails::new)
                .orElseThrow(() -> new UsernameNotFoundException("unbekannt"));
    }

    /** Liefert den angemeldeten Benutzer oder wirft, wenn niemand angemeldet ist. */
    public CurrentUser currentUser() {
        return findCurrentUser().orElseThrow(() -> new NotAuthenticatedException());
    }

    public Optional<CurrentUser> findCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof PortalUserDetails d) return Optional.of(d.user());
        return Optional.empty();
    }

    public Optional<CurrentUser> findById(UUID id) {
        return repo.findById(id).map(a -> new PortalUserDetails(a).user());
    }

    @Transactional
    public CurrentUser register(String email, String rawPassword, String vorname, String nachname, Set<Role> roles) {
        String normalized = email.toLowerCase(Locale.ROOT).trim();
        if (repo.existsByEmail(normalized)) throw new IllegalArgumentException("E-Mail-Adresse ist bereits registriert.");
        if (rawPassword == null || rawPassword.length() < 12)
            throw new IllegalArgumentException("Das Passwort muss mindestens 12 Zeichen lang sein.");
        UserAccount a = repo.save(new UserAccount(normalized, encoder.encode(rawPassword), vorname, nachname, roles));
        return new PortalUserDetails(a).user();
    }

    public boolean exists(String email) {
        return repo.existsByEmail(email.toLowerCase(Locale.ROOT).trim());
    }

    public static class NotAuthenticatedException extends RuntimeException {
        public NotAuthenticatedException() { super("Nicht angemeldet."); }
    }
}
