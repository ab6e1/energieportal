-- Ein Schema pro Modul (Architektur-Dokument: "PostgreSQL, ein Schema pro Modul").
CREATE SCHEMA IF NOT EXISTS identity;
CREATE SCHEMA IF NOT EXISTS distribution;
CREATE SCHEMA IF NOT EXISTS catalog;
CREATE SCHEMA IF NOT EXISTS ordering;
CREATE SCHEMA IF NOT EXISTS handover;
CREATE SCHEMA IF NOT EXISTS audit;

CREATE TABLE identity.user_account (
    id              UUID PRIMARY KEY,
    email           VARCHAR(254) NOT NULL UNIQUE,
    password_hash   VARCHAR(100) NOT NULL,
    vorname         VARCHAR(100) NOT NULL,
    nachname        VARCHAR(100) NOT NULL,
    roles           VARCHAR(200) NOT NULL,
    enabled         BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL
);

CREATE TABLE distribution.distribution (
    id                UUID PRIMARY KEY,
    name              VARCHAR(200) NOT NULL UNIQUE,
    integrations_typ  VARCHAR(30) NOT NULL,
    glaeubiger_id     VARCHAR(35),
    ansprechpartner   VARCHAR(300),
    aktiv             BOOLEAN NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMPTZ NOT NULL
);

CREATE TABLE catalog.tariff (
    id                        UUID PRIMARY KEY,
    tarif_key                 UUID NOT NULL,          -- gleich für alle Versionen eines Tarifs
    version                   INT NOT NULL,
    status                    VARCHAR(20) NOT NULL,   -- ENTWURF, FREIGEGEBEN, ARCHIVIERT
    distribution_id           UUID NOT NULL,
    kundengruppe              VARCHAR(20) NOT NULL,   -- PRIVAT, GEWERBE
    sparte                    VARCHAR(10) NOT NULL,   -- STROM, GAS
    tarifname                 VARCHAR(200),
    lieferant_name            VARCHAR(200),
    lieferant_anschrift       VARCHAR(400),
    lieferant_registergericht VARCHAR(200),
    lieferant_register_nr     VARCHAR(100),
    lieferant_kontakt         VARCHAR(400),
    arbeitspreis_ct_kwh       NUMERIC(10,4),
    grundpreis_eur_monat      NUMERIC(10,2),
    laufzeit_monate           INT,
    verlaengerung             VARCHAR(400),
    kuendigungsfrist          VARCHAR(400),
    preisgarantie             VARCHAR(400),
    preisanpassung            VARCHAR(1000),
    bonus                     VARCHAR(400),
    zahlungsweisen            VARCHAR(200),
    haftung                   VARCHAR(1000),
    schlichtungsstelle        VARCHAR(1000),
    wechsel_hinweis           VARCHAR(400),
    neueinzug_erlaubt         BOOLEAN NOT NULL DEFAULT FALSE,
    plz_praefixe              VARCHAR(2000),          -- leer = bundesweit
    agb_version               VARCHAR(50),
    gueltig_ab                DATE,
    gueltig_bis               DATE,
    erstellt_von              UUID NOT NULL,
    freigegeben_von           UUID,
    freigegeben_am            TIMESTAMPTZ,
    created_at                TIMESTAMPTZ NOT NULL,
    UNIQUE (tarif_key, version)
);
CREATE INDEX ON catalog.tariff (status, sparte, kundengruppe);

CREATE TABLE ordering.auftrag (
    id                         UUID PRIMARY KEY,
    kunde_user_id              UUID NOT NULL,
    erfasst_von_user_id        UUID NOT NULL,
    status                     VARCHAR(30) NOT NULL,
    tariff_id                  UUID NOT NULL,
    tariff_version             INT NOT NULL,
    distribution_id            UUID NOT NULL,
    sparte                     VARCHAR(10) NOT NULL,
    jahresverbrauch_kwh        INT NOT NULL,
    jahreskosten_eur           NUMERIC(12,2),
    abschlag_eur               NUMERIC(12,2),
    -- Lieferadresse & Vertragspartner
    anrede                     VARCHAR(20),
    titel                      VARCHAR(50),
    vorname                    VARCHAR(100),
    nachname                   VARCHAR(100),
    firma                      VARCHAR(200),
    geburtsdatum               DATE,
    land                       VARCHAR(2),
    plz                        VARCHAR(5),
    ort                        VARCHAR(100),
    strasse                    VARCHAR(150),
    hausnummer                 VARCHAR(20),
    -- Kontaktdaten
    telefon_festnetz           VARCHAR(40),
    telefon_mobil              VARCHAR(40),
    fax                        VARCHAR(40),
    email                      VARCHAR(254),
    -- Bankverbindung
    zahlungsart                VARCHAR(20),
    kontoinhaber               VARCHAR(200),
    iban_enc                   VARCHAR(200),  -- AES-GCM verschlüsselt (Art. 32 DSGVO)
    bic                        VARCHAR(11),
    rechnungsadresse_abweichend VARCHAR(500),
    -- Liefertermin & Vorversorger
    wechselart                 VARCHAR(30),
    wunschtermin               DATE,
    zaehlernummer              VARCHAR(50),
    malo_id                    VARCHAR(11),
    melo_id                    VARCHAR(33),
    messstellenbetreiber       VARCHAR(200),
    vorversorger               VARCHAR(200),
    vorversorger_kundennr      VARCHAR(100),
    altvertrag_gekuendigt_zum  DATE,
    -- Abschluss
    rechnung_per_post          BOOLEAN NOT NULL DEFAULT FALSE,
    signaturweg                VARCHAR(30),
    unterschrift_name          VARCHAR(200),
    unterschrift_am            TIMESTAMPTZ,
    eingereicht_ip             VARCHAR(64),
    idempotency_key            VARCHAR(100) UNIQUE,
    portal_auftragsnummer      VARCHAR(100),
    created_at                 TIMESTAMPTZ NOT NULL,
    updated_at                 TIMESTAMPTZ NOT NULL,
    eingereicht_am             TIMESTAMPTZ
);
CREATE INDEX ON ordering.auftrag (kunde_user_id);
CREATE INDEX ON ordering.auftrag (status);

CREATE TABLE ordering.consent (
    id            UUID PRIMARY KEY,
    auftrag_id    UUID NOT NULL REFERENCES ordering.auftrag(id),
    typ           VARCHAR(40) NOT NULL,
    text_version  VARCHAR(50) NOT NULL,
    erteilt       BOOLEAN NOT NULL,
    zeitpunkt     TIMESTAMPTZ NOT NULL,
    ip            VARCHAR(64)
);

CREATE TABLE handover.uebergabe (
    id                     UUID PRIMARY KEY,
    auftrag_id             UUID NOT NULL UNIQUE,
    distribution_id        UUID NOT NULL,
    integrations_typ       VARCHAR(30) NOT NULL,
    status                 VARCHAR(20) NOT NULL,   -- OFFEN, IN_BEARBEITUNG, ERLEDIGT
    bearbeiter_user_id     UUID,
    portal_auftragsnummer  VARCHAR(100),
    created_at             TIMESTAMPTZ NOT NULL,
    erledigt_am            TIMESTAMPTZ
);

-- Audit-Log (R9): unveränderlich, Hash-Kette.
CREATE TABLE audit.audit_entry (
    seq           BIGSERIAL PRIMARY KEY,
    id            UUID NOT NULL UNIQUE,
    zeitpunkt     TIMESTAMPTZ NOT NULL,
    akteur        VARCHAR(100),
    aktion        VARCHAR(60) NOT NULL,
    objekt_typ    VARCHAR(40) NOT NULL,
    objekt_id     VARCHAR(64) NOT NULL,
    details       TEXT,
    ip            VARCHAR(64),
    prev_hash     VARCHAR(64) NOT NULL,
    hash          VARCHAR(64) NOT NULL
);
CREATE INDEX ON audit.audit_entry (objekt_typ, objekt_id);

CREATE FUNCTION audit.forbid_change() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'audit.audit_entry ist unveraenderlich (nur INSERT erlaubt)';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER audit_entry_immutable
    BEFORE UPDATE OR DELETE ON audit.audit_entry
    FOR EACH ROW EXECUTE FUNCTION audit.forbid_change();
