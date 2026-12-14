package de.energieportal;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.modulith.Modulithic;

/**
 * Modularer Monolith der Energievertriebsplattform.
 * Module: identity, distribution, catalog, ordering, handover, audit.
 */
@Modulithic(systemName = "Energieportal")
@SpringBootApplication
public class EnergieportalApplication {
    public static void main(String[] args) {
        SpringApplication.run(EnergieportalApplication.class, args);
    }
}
