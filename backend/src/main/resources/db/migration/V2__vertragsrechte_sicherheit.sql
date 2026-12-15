-- Inkrement 2: Vertragskennung, Widerruf/Kündigung, Dokumente, Nachrichten, Kontosicherheit.
CREATE SCHEMA IF NOT EXISTS declarations;
CREATE SCHEMA IF NOT EXISTS documents;
CREATE SCHEMA IF NOT EXISTS communication;

ALTER TABLE ordering.auftrag ADD COLUMN vertragskennung VARCHAR(20) UNIQUE;
ALTER TABLE ordering.auftrag ADD COLUMN entschieden_am TIMESTAMPTZ;

ALTER TABLE identity.user_account ADD COLUMN failed_logins INT NOT NULL DEFAULT 0;
ALTER TABLE identity.user_account ADD COLUMN locked_until TIMESTAMPTZ;
ALTER TABLE identity.user_account ADD COLUMN mfa_secret_enc VARCHAR(200);
ALTER TABLE identity.user_account ADD COLUMN mfa_enabled BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE identity.user_account ADD COLUMN mfa_last_step BIGINT;
ALTER TABLE identity.user_account ADD COLUMN password_changed_at TIMESTAMPTZ;

-- Widerruf (§ 356a BGB), Kündigung (§ 312k BGB), Datenschutzanliegen (Art. 15–21 DSGVO)
CREATE TABLE declarations.erklaerung (
    id                UUID PRIMARY KEY,
    typ               VARCHAR(20) NOT NULL,
    eingang_am        TIMESTAMPTZ NOT NULL,
    name              VARCHAR(200) NOT NULL,
    vertragskennung   VARCHAR(100),
    email             VARCHAR(254) NOT NULL,
    anschrift         VARCHAR(400),
    kuendigungsart    VARCHAR(20),
    kuendigung_zum    DATE,
    grund             VARCHAR(2000),
    auftrag_id        UUID,
    kunde_user_id     UUID,
    fristgerecht      BOOLEAN,
    ip                VARCHAR(64),
    status            VARCHAR(20) NOT NULL,
    bearbeiter_user_id UUID,
    weitergeleitet_am TIMESTAMPTZ,
    erledigt_am       TIMESTAMPTZ,
    bemerkung         VARCHAR(2000)
);
CREATE INDEX ON declarations.erklaerung (status, eingang_am);
CREATE INDEX ON declarations.erklaerung (auftrag_id);

CREATE TABLE documents.dokument (
    id            UUID PRIMARY KEY,
    typ           VARCHAR(40) NOT NULL,
    auftrag_id    UUID,
    kunde_user_id UUID,
    dateiname     VARCHAR(200) NOT NULL,
    mime          VARCHAR(100) NOT NULL,
    sha256        VARCHAR(64) NOT NULL,
    groesse       INT NOT NULL,
    inhalt        BYTEA NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL
);
CREATE INDEX ON documents.dokument (auftrag_id);
CREATE INDEX ON documents.dokument (kunde_user_id);

CREATE TABLE communication.nachricht (
    id             UUID PRIMARY KEY,
    empfaenger     VARCHAR(254) NOT NULL,
    betreff        VARCHAR(300) NOT NULL,
    text           TEXT NOT NULL,
    dokument_id    UUID,
    bezug          VARCHAR(100),
    status         VARCHAR(20) NOT NULL,
    versuche       INT NOT NULL DEFAULT 0,
    letzter_fehler VARCHAR(1000),
    created_at     TIMESTAMPTZ NOT NULL,
    gesendet_am    TIMESTAMPTZ
);
CREATE INDEX ON communication.nachricht (status, created_at);
CREATE INDEX ON communication.nachricht (bezug);
