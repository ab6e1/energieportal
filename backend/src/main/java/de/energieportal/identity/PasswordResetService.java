package de.energieportal.identity;

import de.energieportal.communication.CommunicationService;
import de.energieportal.shared.DomainException;
import de.energieportal.shared.SecureTokens;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * "Passwort vergessen" und Einladung von Kunden, deren Auftrag der Vertrieb erfasst hat.
 * Die Antwort auf eine Rücksetzanfrage verrät nicht, ob ein Konto existiert (keine Konto-Enumeration).
 */
@Service
public class PasswordResetService {
    static final Duration RESET_TTL = Duration.ofHours(1);
    static final Duration INVITE_TTL = Duration.ofDays(7);

    private final UserAccountRepository accounts;
    private final PasswordTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final CommunicationService communication;
    private final ApplicationEventPublisher events;
    private final String baseUrl;

    PasswordResetService(UserAccountRepository accounts, PasswordTokenRepository tokens, PasswordEncoder encoder,
                         CommunicationService communication, ApplicationEventPublisher events,
                         @Value("${energieportal.public-base-url}") String baseUrl) {
        this.accounts = accounts;
        this.tokens = tokens;
        this.encoder = encoder;
        this.communication = communication;
        this.events = events;
        this.baseUrl = baseUrl;
    }

    @Transactional
    public void requestReset(String email) {
        accounts.findByEmail(norm(email)).filter(UserAccount::isEnabled).ifPresent(a -> {
            String token = issue(a.getId(), PasswordToken.Zweck.RESET, RESET_TTL);
            communication.queue(a.getEmail(), "Passwort zurücksetzen",
                    "Guten Tag " + a.getVorname() + " " + a.getNachname() + ",\n\nüber den folgenden Link können Sie innerhalb von "
                            + "einer Stunde ein neues Passwort festlegen:\n\n" + baseUrl + "/passwort-neu?token=" + token
                            + "\n\nHaben Sie das nicht angefordert, ignorieren Sie diese E-Mail; Ihr Passwort bleibt unverändert.\n\nIhr Energieportal\n",
                    null, "Konto:" + a.getId());
        });
    }

    /**
     * Kundenkonto für einen vom Vertrieb erfassten Auftrag: vorhandenes Konto verwenden, sonst ein nicht aktiviertes
     * Konto mit zufälligem Passwort anlegen (Anmeldung erst nach Einladung möglich).
     */
    @Transactional
    public CurrentUser ensureCustomer(String email, String vorname, String nachname) {
        String e = norm(email);
        Optional<UserAccount> existing = accounts.findByEmail(e);
        if (existing.isPresent()) {
            UserAccount a = existing.get();
            if (a.isStaff()) throw DomainException.invalid("Diese E-Mail-Adresse gehört zu einem Mitarbeiterkonto.");
            return new PortalUserDetails(a).user();
        }
        UserAccount a = new UserAccount(e, encoder.encode(SecureTokens.newToken()), vorname.trim(), nachname.trim(), Set.of(Role.PRIVATKUNDE));
        a.markInvited();
        return new PortalUserDetails(accounts.save(a)).user();
    }

    /** Einladung zum Kundenkonto, sofern das Konto noch nicht aktiviert ist. */
    @Transactional
    public boolean inviteIfNotActivated(UUID userId, String anlass) {
        UserAccount a = accounts.findById(userId).orElseThrow(() -> DomainException.notFound("Benutzer"));
        if (a.isAktiviert()) return false;
        String token = issue(a.getId(), PasswordToken.Zweck.EINLADUNG, INVITE_TTL);
        communication.queue(a.getEmail(), "Ihr Kundenkonto im Energieportal",
                "Guten Tag " + a.getVorname() + " " + a.getNachname() + ",\n\n" + anlass + "\n\nIn Ihrem Kundenkonto sehen Sie Ihre "
                        + "Verträge und Dokumente und können Verträge widerrufen oder kündigen. Legen Sie innerhalb von 7 Tagen Ihr Passwort fest:\n\n"
                        + baseUrl + "/passwort-neu?token=" + token + "&einladung=1\n\n"
                        + "Widerruf und Kündigung sind auch ohne Konto möglich: " + baseUrl + "/widerrufen und " + baseUrl + "/kuendigen\n\nIhr Energieportal\n",
                null, "Konto:" + a.getId());
        return true;
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        if (token == null || token.length() < 20 || token.length() > 100) throw invalidToken();
        PasswordToken t = tokens.findById(SecureTokens.hash(token)).filter(PasswordToken::usable).orElseThrow(PasswordResetService::invalidToken);
        UserAccount a = accounts.findById(t.getUserId()).filter(UserAccount::isEnabled).orElseThrow(PasswordResetService::invalidToken);
        IdentityService.checkPassword(newPassword, a.getEmail());
        t.use();
        a.changePassword(encoder.encode(newPassword));
        a.activate();
        a.unlock();
        events.publishEvent(new AuthEvents.PasswordChanged(a.getId()));
    }

    private String issue(UUID userId, PasswordToken.Zweck zweck, Duration ttl) {
        tokens.invalidateAll(userId);
        String token = SecureTokens.newToken();
        tokens.save(new PasswordToken(SecureTokens.hash(token), userId, zweck, Instant.now().plus(ttl)));
        return token;
    }

    private static DomainException invalidToken() {
        return DomainException.invalid("Der Link ist ungültig oder abgelaufen. Bitte fordern Sie einen neuen an.");
    }

    private static String norm(String e) { return e == null ? "" : e.toLowerCase(Locale.ROOT).trim(); }
}
