package de.energieportal;

import de.energieportal.identity.IdentityService;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;

/** Authentifizierung mit echtem Portal-Principal für MockMvc-Tests. */
final class TestAuth {
    private TestAuth() {}

    static Authentication of(IdentityService identity, String email) {
        UserDetails d = identity.loadUserByUsername(email);
        return UsernamePasswordAuthenticationToken.authenticated(d, null, d.getAuthorities());
    }
}
