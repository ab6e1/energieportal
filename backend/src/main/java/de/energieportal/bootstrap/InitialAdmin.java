package de.energieportal.bootstrap;

import de.energieportal.identity.IdentityService;
import de.energieportal.identity.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Legt beim ersten Start in Produktion das erste Administrationskonto an (INITIAL_ADMIN_EMAIL/-PASSWORD).
 * Läuft nur, wenn das Konto noch nicht existiert; die Zwei-Faktor-Einrichtung wird beim ersten Login erzwungen.
 * Nach dem ersten Login die Variablen aus der .env entfernen.
 */
@Component
class InitialAdmin implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(InitialAdmin.class);
    private final IdentityService identity;
    private final String email;
    private final String password;

    InitialAdmin(IdentityService identity, @Value("${energieportal.initial-admin.email:}") String email,
                 @Value("${energieportal.initial-admin.password:}") String password) {
        this.identity = identity;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank() || identity.exists(email)) return;
        identity.register(email, password, "Erst", "Administrator", Set.of(Role.ADMIN));
        log.warn("Erstes Administrationskonto {} angelegt. Bitte INITIAL_ADMIN_PASSWORD jetzt aus der Konfiguration entfernen.", email);
    }
}
