package de.energieportal.identity;

/** Rollen nach Architektur-Dokument (Identity & Access). */
public enum Role {
    PRIVATKUNDE, GEWERBEKUNDE, VERTRIEB, BACKOFFICE, ADMIN;

    public boolean isStaff() {
        return this == VERTRIEB || this == BACKOFFICE || this == ADMIN;
    }
}
