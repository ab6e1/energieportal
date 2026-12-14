package de.energieportal.identity;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/auth")
class AuthController {
    private final AuthenticationManager authManager;
    private final SecurityContextRepository contextRepo;
    private final IdentityService identity;

    AuthController(AuthenticationManager authManager, SecurityContextRepository contextRepo, IdentityService identity) {
        this.authManager = authManager;
        this.contextRepo = contextRepo;
        this.identity = identity;
    }

    record LoginRequest(@NotBlank String email, @NotBlank String password) {}
    record RegisterRequest(@Email @NotBlank String email, @NotBlank @Size(min = 12, max = 128) String password,
                           @NotBlank @Size(max = 100) String vorname, @NotBlank @Size(max = 100) String nachname) {}

    /** Liefert das CSRF-Token (Cookie XSRF-TOKEN wird dabei gesetzt). */
    @GetMapping("/csrf")
    Map<String, String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName());
    }

    @GetMapping("/me")
    ResponseEntity<CurrentUser> me() {
        return identity.findCurrentUser().map(ResponseEntity::ok).orElse(ResponseEntity.noContent().build());
    }

    @PostMapping("/login")
    ResponseEntity<?> login(@Valid @RequestBody LoginRequest req, HttpServletRequest request, HttpServletResponse response) {
        try {
            Authentication auth = authManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(req.email(), req.password()));
            if (request.getSession(false) != null) request.changeSessionId(); // Session-Fixation verhindern
            SecurityContext ctx = SecurityContextHolder.createEmptyContext();
            ctx.setAuthentication(auth);
            SecurityContextHolder.setContext(ctx);
            contextRepo.saveContext(ctx, request, response);
            return ResponseEntity.ok(((PortalUserDetails) auth.getPrincipal()).user());
        } catch (AuthenticationException e) {
            return ResponseEntity.status(401).body(Map.of("message", "E-Mail oder Passwort ist falsch."));
        }
    }

    /** Selbstregistrierung nur für Privatkunden; Gewerbekonten legt der Vertrieb an. */
    @PostMapping("/register")
    ResponseEntity<CurrentUser> register(@Valid @RequestBody RegisterRequest req) {
        return ResponseEntity.status(201).body(
                identity.register(req.email(), req.password(), req.vorname(), req.nachname(), Set.of(Role.PRIVATKUNDE)));
    }
}
