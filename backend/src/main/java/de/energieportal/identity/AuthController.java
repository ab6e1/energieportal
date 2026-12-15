package de.energieportal.identity;

import de.energieportal.shared.ClientIp;
import de.energieportal.shared.DomainException;
import de.energieportal.shared.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Anmeldung in zwei Stufen: Passwort, danach – falls eingerichtet oder für Mitarbeitende vorgeschrieben – TOTP.
 * Bis zur zweiten Stufe ist die Sitzung NICHT authentifiziert; nur eine vorläufige Benutzer-ID liegt in der Session.
 */
@RestController
@RequestMapping("/api/auth")
class AuthController {
    private static final String PENDING = "mfa.pending.user";
    private static final String PENDING_AT = "mfa.pending.at";
    private static final String SETUP_SECRET = "mfa.setup.secret";
    private static final long PENDING_SECONDS = 300;

    private final AuthenticationManager authManager;
    private final SecurityContextRepository contextRepo;
    private final IdentityService identity;
    private final RateLimiter limiter;
    @org.springframework.beans.factory.annotation.Autowired private PasswordResetService resets;

    AuthController(AuthenticationManager authManager, SecurityContextRepository contextRepo, IdentityService identity, RateLimiter limiter) {
        this.authManager = authManager;
        this.contextRepo = contextRepo;
        this.identity = identity;
        this.limiter = limiter;
    }

    record LoginRequest(@NotBlank @Size(max = 254) String email, @NotBlank @Size(max = 128) String password) {}
    record RegisterRequest(@Email @NotBlank @Size(max = 254) String email, @NotBlank @Size(min = 12, max = 128) String password,
                           @NotBlank @Size(max = 100) String vorname, @NotBlank @Size(max = 100) String nachname) {}
    record CodeRequest(@NotBlank @Size(max = 10) String code) {}
    record PasswordRequest(@NotBlank String aktuell, @NotBlank @Size(min = 12, max = 128) String neu) {}
    record LoginResult(String status, CurrentUser user) {}

    @GetMapping("/csrf")
    Map<String, String> csrf(CsrfToken token) { return Map.of("headerName", token.getHeaderName()); }

    @GetMapping("/me")
    ResponseEntity<CurrentUser> me() {
        return identity.findCurrentUser().map(ResponseEntity::ok).orElse(ResponseEntity.noContent().build());
    }

    @PostMapping("/login")
    ResponseEntity<?> login(@Valid @RequestBody LoginRequest req, HttpServletRequest request, HttpServletResponse response) {
        String ip = ClientIp.of(request);
        limiter.check("login-ip:" + ip, 30, 900);
        limiter.check("login-user:" + req.email().toLowerCase(), 10, 900);
        Authentication auth;
        try {
            auth = authManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(req.email(), req.password()));
        } catch (LockedException e) {
            identity.loginFailed(req.email(), ip);
            return ResponseEntity.status(423).body(Map.of("message", "Das Konto ist nach mehreren Fehlversuchen vorübergehend gesperrt. Bitte später erneut versuchen."));
        } catch (AuthenticationException e) {
            identity.loginFailed(req.email(), ip);
            return ResponseEntity.status(401).body(Map.of("message", "E-Mail oder Passwort ist falsch."));
        }
        CurrentUser user = ((PortalUserDetails) auth.getPrincipal()).user();
        IdentityService.MfaState mfa = identity.mfaStateFor(user.id());
        if (mfa == IdentityService.MfaState.NONE) {
            complete(user.id(), request, response, false);
            return ResponseEntity.ok(new LoginResult("OK", user));
        }
        HttpSession s = request.getSession(true);
        request.changeSessionId();
        s.setAttribute(PENDING, user.id());
        s.setAttribute(PENDING_AT, Instant.now().getEpochSecond());
        s.removeAttribute(SETUP_SECRET);
        return ResponseEntity.ok(new LoginResult(mfa == IdentityService.MfaState.VERIFY ? "MFA_REQUIRED" : "MFA_SETUP_REQUIRED", null));
    }

    @PostMapping("/mfa")
    ResponseEntity<?> mfa(@Valid @RequestBody CodeRequest req, HttpServletRequest request, HttpServletResponse response) {
        UUID pending = pending(request);
        limiter.check("mfa:" + pending, 5, 300);
        if (!identity.verifyMfa(pending, req.code().trim())) {
            identity.loginFailed(identity.account(pending).getEmail(), ClientIp.of(request));
            return ResponseEntity.status(401).body(Map.of("message", "Der Code ist ungültig."));
        }
        complete(pending, request, response, true);
        return ResponseEntity.ok(new LoginResult("OK", identity.details(pending).user()));
    }

    /** Einrichtung: während der Anmeldung (Pflicht für Mitarbeitende) oder freiwillig im Konto. */
    @GetMapping("/mfa/setup")
    Map<String, String> setupStart(HttpServletRequest request) {
        UUID uid = setupUser(request);
        String secret = identity.newMfaSecret();
        request.getSession().setAttribute(SETUP_SECRET, secret);
        return Map.of("secret", secret, "otpauthUri", identity.mfaUri(identity.account(uid).getEmail(), secret));
    }

    @PostMapping("/mfa/setup")
    ResponseEntity<?> setupFinish(@Valid @RequestBody CodeRequest req, HttpServletRequest request, HttpServletResponse response) {
        UUID uid = setupUser(request);
        limiter.check("mfa-setup:" + uid, 10, 300);
        String secret = (String) request.getSession().getAttribute(SETUP_SECRET);
        if (secret == null) throw DomainException.invalid("Bitte die Einrichtung neu starten.");
        if (!identity.enrollMfa(uid, secret, req.code().trim()))
            return ResponseEntity.status(422).body(Map.of("message", "Der Code passt nicht. Bitte Uhrzeit des Geräts prüfen und erneut versuchen."));
        request.getSession().removeAttribute(SETUP_SECRET);
        if (identity.findCurrentUser().isEmpty()) complete(uid, request, response, true);
        return ResponseEntity.ok(new LoginResult("OK", identity.details(uid).user()));
    }

    @PostMapping("/password")
    ResponseEntity<Void> changePassword(@Valid @RequestBody PasswordRequest req) {
        identity.changePassword(identity.currentUser().id(), req.aktuell(), req.neu());
        return ResponseEntity.noContent().build();
    }

    record ResetRequest(@NotBlank @Email @Size(max = 254) String email) {}
    record ResetConfirm(@NotBlank @Size(max = 100) String token, @NotBlank @Size(min = 12, max = 128) String neu) {}

    /** Antwortet immer gleich (204), damit nicht erkennbar ist, ob ein Konto existiert. */
    @PostMapping("/password-reset/request")
    ResponseEntity<Void> requestReset(@Valid @RequestBody ResetRequest req, HttpServletRequest request) {
        limiter.check("reset-ip:" + ClientIp.of(request), 10, 3600);
        limiter.check("reset-mail:" + req.email().toLowerCase(), 3, 3600);
        resets.requestReset(req.email());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/password-reset")
    ResponseEntity<Void> reset(@Valid @RequestBody ResetConfirm req, HttpServletRequest request) {
        limiter.check("reset-confirm:" + ClientIp.of(request), 20, 3600);
        resets.resetPassword(req.token(), req.neu());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/register")
    ResponseEntity<CurrentUser> register(@Valid @RequestBody RegisterRequest req, HttpServletRequest request) {
        limiter.check("register:" + ClientIp.of(request), 5, 3600);
        return ResponseEntity.status(201).body(
                identity.register(req.email(), req.password(), req.vorname(), req.nachname(), Set.of(Role.PRIVATKUNDE)));
    }

    private UUID pending(HttpServletRequest request) {
        HttpSession s = request.getSession(false);
        if (s == null || s.getAttribute(PENDING) == null) throw DomainException.invalid("Bitte zuerst mit Passwort anmelden.");
        long at = (Long) s.getAttribute(PENDING_AT);
        if (Instant.now().getEpochSecond() - at > PENDING_SECONDS) {
            s.removeAttribute(PENDING);
            throw DomainException.invalid("Die Anmeldung ist abgelaufen. Bitte erneut anmelden.");
        }
        return (UUID) s.getAttribute(PENDING);
    }

    private UUID setupUser(HttpServletRequest request) {
        return identity.findCurrentUser().map(CurrentUser::id).orElseGet(() -> pending(request));
    }

    private void complete(UUID userId, HttpServletRequest request, HttpServletResponse response, boolean mfa) {
        PortalUserDetails d = identity.details(userId);
        if (request.getSession(false) != null) {
            request.changeSessionId(); // Session-Fixation verhindern
            request.getSession().removeAttribute(PENDING);
            request.getSession().removeAttribute(PENDING_AT);
        }
        SecurityContext ctx = SecurityContextHolder.createEmptyContext();
        ctx.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(d, null, d.getAuthorities()));
        SecurityContextHolder.setContext(ctx);
        contextRepo.saveContext(ctx, request, response);
        identity.loginSucceeded(userId, ClientIp.of(request), mfa);
    }
}
