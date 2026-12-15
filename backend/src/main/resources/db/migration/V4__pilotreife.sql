-- Inkrement 5 (Pilotreife): Passwort-Zurücksetzen/Einladung, Auftragserfassung durch den Vertrieb mit Offline-Unterschrift.
ALTER TABLE identity.user_account ADD COLUMN aktiviert BOOLEAN NOT NULL DEFAULT TRUE;

CREATE TABLE identity.passwort_token (
    token_hash VARCHAR(64) PRIMARY KEY,
    user_id    UUID NOT NULL REFERENCES identity.user_account(id),
    zweck      VARCHAR(20) NOT NULL,
    gueltig_bis TIMESTAMPTZ NOT NULL,
    genutzt_am TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX ON identity.passwort_token (user_id);

ALTER TABLE ordering.auftrag ADD COLUMN unterschrift_dokument_id UUID;
ALTER TABLE ordering.consent ADD COLUMN nachweis VARCHAR(20) NOT NULL DEFAULT 'ONLINE';
