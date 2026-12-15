package de.energieportal.identity;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import java.util.Collection;

class PortalUserDetails implements UserDetails {
    private final CurrentUser user;
    private final String passwordHash;
    private final boolean enabled;
    private final boolean locked;

    PortalUserDetails(UserAccount a) {
        this.user = new CurrentUser(a.getId(), a.getEmail(), a.getVorname(), a.getNachname(), a.getRoles());
        this.passwordHash = a.getPasswordHash();
        this.enabled = a.isEnabled();
        this.locked = a.isLocked();
    }

    CurrentUser user() { return user; }

    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        return user.roles().stream().map(r -> new SimpleGrantedAuthority("ROLE_" + r.name())).toList();
    }
    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return user.email(); }
    @Override public boolean isEnabled() { return enabled; }
    @Override public boolean isAccountNonLocked() { return !locked; }
}
