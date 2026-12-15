-- Inkrement 3: Gewerbekunden (Anfrage → individuelles Angebot), Termine (Jitsi), Provisionen.
CREATE SCHEMA IF NOT EXISTS business;
CREATE SCHEMA IF NOT EXISTS meetings;
CREATE SCHEMA IF NOT EXISTS commissions;

CREATE TABLE business.anfrage (
    id                 UUID PRIMARY KEY,
    firma              VARCHAR(200) NOT NULL,
    ansprechpartner    VARCHAR(200) NOT NULL,
    email              VARCHAR(254) NOT NULL,
    telefon            VARCHAR(50),
    plz                VARCHAR(5) NOT NULL,
    ort                VARCHAR(100),
    strom_kwh          INT,
    gas_kwh            INT,
    abnahmestellen     INT NOT NULL DEFAULT 1,
    nachricht          VARCHAR(4000),
    status             VARCHAR(30) NOT NULL,
    zugewiesen_user_id UUID,
    datenschutz_version VARCHAR(40) NOT NULL,
    ip                 VARCHAR(64),
    eingang_am         TIMESTAMPTZ NOT NULL,
    updated_at         TIMESTAMPTZ NOT NULL
);
CREATE INDEX ON business.anfrage (status, eingang_am);

CREATE TABLE business.angebot (
    id                   UUID PRIMARY KEY,
    anfrage_id           UUID NOT NULL REFERENCES business.anfrage(id),
    nummer               VARCHAR(20) NOT NULL UNIQUE,
    distribution_id      UUID NOT NULL,
    lieferant            VARCHAR(200) NOT NULL,
    sparte               VARCHAR(10) NOT NULL,
    jahresverbrauch_kwh  INT NOT NULL,
    arbeitspreis_ct      NUMERIC(10,4) NOT NULL,
    grundpreis_eur_monat NUMERIC(10,2) NOT NULL,
    laufzeit_monate      INT NOT NULL,
    preisgarantie_bis    DATE,
    gueltig_bis          DATE NOT NULL,
    bemerkung            VARCHAR(2000),
    provision_eur        NUMERIC(10,2),
    status               VARCHAR(20) NOT NULL,
    token_hash           VARCHAR(64) UNIQUE,
    erstellt_von         UUID NOT NULL,
    created_at           TIMESTAMPTZ NOT NULL,
    versendet_am         TIMESTAMPTZ,
    entschieden_am       TIMESTAMPTZ,
    annahme_weg          VARCHAR(20),
    annahme_name         VARCHAR(200),
    annahme_ip           VARCHAR(64),
    dokument_id          UUID,
    unterschrift_dokument_id UUID
);
CREATE INDEX ON business.angebot (anfrage_id);

CREATE TABLE meetings.termin (
    id                  UUID PRIMARY KEY,
    titel               VARCHAR(200) NOT NULL,
    beschreibung        VARCHAR(2000),
    typ                 VARCHAR(20) NOT NULL,
    beginn              TIMESTAMPTZ NOT NULL,
    ende                TIMESTAMPTZ NOT NULL,
    raum                VARCHAR(64) NOT NULL UNIQUE,
    organisator_user_id UUID NOT NULL,
    anfrage_id          UUID,
    status              VARCHAR(20) NOT NULL,
    created_at          TIMESTAMPTZ NOT NULL,
    CHECK (ende > beginn)
);
CREATE INDEX ON meetings.termin (beginn);

CREATE TABLE meetings.teilnehmer (
    id         UUID PRIMARY KEY,
    termin_id  UUID NOT NULL REFERENCES meetings.termin(id) ON DELETE CASCADE,
    name       VARCHAR(200) NOT NULL,
    email      VARCHAR(254) NOT NULL,
    user_id    UUID,
    token_hash VARCHAR(64) UNIQUE,
    moderator  BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX ON meetings.teilnehmer (termin_id);
CREATE INDEX ON meetings.teilnehmer (user_id);

CREATE TABLE commissions.regel (
    id              UUID PRIMARY KEY,
    distribution_id UUID NOT NULL,
    sparte          VARCHAR(10) NOT NULL,
    kundengruppe    VARCHAR(10) NOT NULL,
    fix_eur         NUMERIC(10,2) NOT NULL DEFAULT 0,
    pro_mwh_eur     NUMERIC(10,2) NOT NULL DEFAULT 0,
    gueltig_ab      DATE NOT NULL,
    erstellt_von    UUID NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL
);
CREATE INDEX ON commissions.regel (distribution_id, sparte, kundengruppe, gueltig_ab);

CREATE TABLE commissions.provision (
    id                  UUID PRIMARY KEY,
    quelle              VARCHAR(10) NOT NULL,
    quelle_id           UUID NOT NULL,
    kennung             VARCHAR(30) NOT NULL,
    distribution_id     UUID NOT NULL,
    vermittler_user_id  UUID,
    sparte              VARCHAR(10) NOT NULL,
    kundengruppe        VARCHAR(10) NOT NULL,
    jahresverbrauch_kwh INT NOT NULL,
    betrag_eur          NUMERIC(10,2) NOT NULL,
    regel_id            UUID,
    status              VARCHAR(20) NOT NULL,
    rueckforderung      BOOLEAN NOT NULL DEFAULT FALSE,
    entstanden_am       TIMESTAMPTZ NOT NULL,
    storniert_am        TIMESTAMPTZ,
    abgerechnet_am      TIMESTAMPTZ,
    abrechnung_ref      VARCHAR(100),
    UNIQUE (quelle, quelle_id)
);
CREATE INDEX ON commissions.provision (vermittler_user_id, entstanden_am);
CREATE INDEX ON commissions.provision (status);
