package de.energieportal;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/** Verifiziert die Modulgrenzen (keine Zyklen, keine Zugriffe auf interne Typen) und erzeugt Moduldiagramme. */
class ModularityTest {
    static final ApplicationModules modules = ApplicationModules.of(EnergieportalApplication.class);

    @Test
    void verifiesModularStructure() {
        modules.verify();
    }

    @Test
    void writesDocumentation() {
        new Documenter(modules).writeModulesAsPlantUml().writeIndividualModulesAsPlantUml();
    }
}
