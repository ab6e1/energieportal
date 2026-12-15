package de.energieportal.identity;

import de.energieportal.shared.DomainException;
import de.energieportal.shared.FieldEncryptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

/** Öffentliche Fassade des Moduls Identity. */
@Service
public class IdentityService implements UserDetailsService {
    private static final List<String> WEAK = List.of("passwort", "password", "123456", "qwertz", "qwerty", "energieportal");

    private final UserAccountRepository repo;
    private final PasswordEncoder encoder;
    private final FieldEncryptor encryptor;
    private final ApplicationEventPublisher events;
    private final int maxFailed;
    private final int lockMinutes;
    private final boolean mfaRequiredForStaff;

    IdentityService(UserAccountRepository repo, PasswordEncoder encoder, FieldEncryptor encryptor, ApplicationEventPublisher events,
                    @Value("${energieportal.security.max-failed-logins}") int maxFailed,
                    @Value("${energieportal.security.lock-minutes}") int lockMinutes,
                    @Value("${energieportal.security.mfa-required-for-staff}") boolean mfaRequiredForStaff) {
        this.repo = repo;
        this.encoder = encoder;
        this.encryptor = encryptor;
        this.events = events;
        this.maxFailed = maxFailed;
        this.lockMinutes = lockMinutes;
        this.mfaRequiredForStaff = mfaRequiredForStaff;
    }

    @Override
    public PortalUserDetails loadUserByUsername(String email) {
        return repo.findByEmail(norm(email)).map(PortalUserDetails::new)
                .orElseThrow(() -> new UsernameNotFoundException("unbekannt"));
    }

    public CurrentUser currentUser() { return findCurrentUser().orElseThrow(NotAuthenticatedException::new); }

    public Optional<CurrentUser> findCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof PortalUserDetails d) return Optional.of(d.user());
        return Optional.empty();
    }

    public Optional<CurrentUser> findByEmail(String email) {
        return email == null ? Optional.empty() : repo.findByEmail(norm(email)).filter(UserAccount::isEnabled).map(a -> new PortalUserDetails(a).user());
    }

    public Optional<CurrentUser> findById(UUID id) { return repo.findById(id).map(a -> new PortalUserDetails(a).user()); }

    PortalUserDetails details(UUID id) { return new PortalUserDetails(account(id)); }

    UserAccount account(UUID id) { return repo.findById(id).orElseThrow(() -> DomainException.notFound("Benutzer")); }

    @Transactional
    public CurrentUser register(String email, String rawPassword, String vorname, String nachname, Set<Role> roles) {
        String normalized = norm(email);
        Optional<UserAccount> existing = repo.findByEmail(normalized);
        if (existing.isPresent() && !existing.get().isAktiviert())
            throw new IllegalArgumentException("Für diese E-Mail-Adresse wurde bei einem Auftrag bereits ein Konto angelegt. Bitte über „Passwort vergessen“ ein Passwort festlegen.");
        if (existing.isPresent()) throw new IllegalArgumentException("E-Mail-Adresse ist bereits registriert.");
        checkPassword(rawPassword, normalized);
        UserAccount a = repo.save(new UserAccount(normalized, encoder.encode(rawPassword), vorname.trim(), nachname.trim(), roles));
        return new PortalUserDetails(a).user();
    }

    public boolean exists(String email) { return repo.existsByEmail(norm(email)); }

    static void checkPassword(String pw, String email) {
        if (pw == null || pw.length() < 12 || pw.length() > 128)
            throw DomainException.invalid("Das Passwort muss 12 bis 128 Zeichen lang sein.");
        String lower = pw.toLowerCase(Locale.ROOT);
        String local = email == null ? "" : email.split("@")[0];
        if (WEAK.stream().anyMatch(lower::contains) || (local.length() >= 4 && lower.contains(local)))
            throw DomainException.invalid("Das Passwort ist zu leicht zu erraten.");
    }

    // ---------- Anmeldung: Sperre und MFA ----------

    /** Fehlversuch in eigener Transaktion, damit er auch bei abgebrochener Anmeldung zählt. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void loginFailed(String email, String ip) {
        Optional<UserAccount> a = repo.findByEmail(norm(email));
        boolean locked = a.map(x -> x.registerFailure(maxFailed, lockMinutes)).orElse(false);
        events.publishEvent(new AuthEvents.LoginFailed(norm(email), ip, locked));
    }

    @Transactional
    public void loginSucceeded(UUID userId, String ip, boolean mfa) {
        account(userId).registerSuccess();
        events.publishEvent(new AuthEvents.LoginSucceeded(userId, ip, mfa));
    }

    public enum MfaState { NONE, VERIFY, SETUP }

    @Transactional(readOnly = true)
    public MfaState mfaStateFor(UUID userId) {
        UserAccount a = account(userId);
        if (a.isMfaEnabled()) return MfaState.VERIFY;
        if (mfaRequiredForStaff && a.isStaff()) return MfaState.SETUP;
        return MfaState.NONE;
    }

    @Transactional
    public boolean verifyMfa(UUID userId, String code) {
        UserAccount a = account(userId);
        if (!a.isMfaEnabled()) return false;
        String secret = encryptor.decrypt(a.getMfaSecretEnc());
        OptionalLong step = Totp.verify(secret, code, Instant.now().getEpochSecond());
        return step.isPresent() && a.acceptMfaStep(step.getAsLong());
    }

    public String newMfaSecret() { return Totp.newSecret(); }

    public String mfaUri(String email, String secret) { return Totp.uri("Energieportal", email, secret); }

    @Transactional
    public boolean enrollMfa(UUID userId, String secret, String code) {
        OptionalLong step = Totp.verify(secret, code, Instant.now().getEpochSecond());
        if (step.isEmpty()) return false;
        UserAccount a = account(userId);
        a.enableMfa(encryptor.encrypt(secret));
        a.acceptMfaStep(step.getAsLong());
        events.publishEvent(new AuthEvents.MfaEnrolled(userId));
        return true;
    }

    @Transactional
    public void changePassword(UUID userId, String current, String neu) {
        UserAccount a = account(userId);
        if (!encoder.matches(current, a.getPasswordHash())) throw DomainException.invalid("Das aktuelle Passwort ist falsch.");
        checkPassword(neu, a.getEmail());
        a.changePassword(encoder.encode(neu));
        events.publishEvent(new AuthEvents.PasswordChanged(userId));
    }

    // ---------- Verwaltung (Admin) ----------

    @Transactional(readOnly = true)
    public List<UserAccount> allAccounts() { return repo.findAll(org.springframework.data.domain.Sort.by("createdAt").descending()); }

    @Transactional
    public UserAccount createByAdmin(UUID admin, String email, String pw, String vorname, String nachname, Set<Role> roles) {
        CurrentUser u = register(email, pw, vorname, nachname, roles);
        events.publishEvent(new AuthEvents.AccountChanged(u.id(), admin, "ANGELEGT", roles));
        return account(u.id());
    }

    @Transactional
    public UserAccount adminChange(UUID admin, UUID userId, String action, Set<Role> roles) {
        if (admin.equals(userId) && !action.equals("UNLOCK")) throw DomainException.invalid("Eigenes Konto bitte nicht über die Verwaltung ändern.");
        UserAccount a = account(userId);
        switch (action) {
            case "DISABLE" -> a.setEnabled(false);
            case "ENABLE" -> a.setEnabled(true);
            case "UNLOCK" -> a.unlock();
            case "RESET_MFA" -> a.resetMfa();
            case "ROLES" -> a.setRoles(roles);
            default -> throw DomainException.invalid("Unbekannte Aktion.");
        }
        events.publishEvent(new AuthEvents.AccountChanged(userId, admin, action, a.getRoles()));
        return a;
    }

    /** Sperrt das Konto nach Löschantrag (Daten bleiben bis zum Ende der Aufbewahrungsfrist gesperrt). */
    @Transactional
    public void disableSelf(UUID userId) { account(userId).setEnabled(false); }

    private static String norm(String email) { return email == null ? "" : email.toLowerCase(Locale.ROOT).trim(); }

    public static class NotAuthenticatedException extends RuntimeException {
        public NotAuthenticatedException() { super("Nicht angemeldet."); }
    }
}
