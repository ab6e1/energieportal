# Energieportal – Vermittlungsplattform für Strom und Gas (Inkrement 1)

Modularer Monolith nach dem Architektur-Dokument (Spring Boot 4.2 + Spring Modulith 2.2, PostgreSQL, Next.js 16).

## Module (Backend, `de.energieportal.*`)
| Modul | Inhalt |
|---|---|
| `identity` | Konten, Rollen (PRIVATKUNDE, GEWERBEKUNDE, VERTRIEB, BACKOFFICE, ADMIN), Session-Login, CSRF |
| `distribution` | Distributionen als Konfiguration (Integrationstyp API / DATEIAUSTAUSCH / ASSISTIERT_MANUELL) |
| `catalog` | Tarife mit Pflichtangaben § 41 Abs. 1 EnWG, Versionierung, Vier-Augen-Freigabe, Preisberechnung |
| `ordering` | Auftrag (Felder wie POWERCOWNT-Partnerportal), Einwilligungen versioniert, Idempotenz, IBAN AES-GCM-verschlüsselt, MaLo-/IBAN-Prüfung |
| `handover` | `SupplierGateway`-Port; `AssistedManualAdapter` (Pilot): Übergabeaufgabe + Kopierhilfe fürs Back-Office |
| `audit` | Unveränderliches Protokoll mit Hash-Kette (DB-Trigger verhindert UPDATE/DELETE), inkl. Anmeldungen |
| `declarations` | Widerruf (§ 356a BGB) und Kündigung (§ 312k BGB) **ohne Login**, Eingangsbestätigung in Textform, Löschanträge, Back-Office-Bearbeitung mit Wochenfrist (§ 41b EnWG) |
| `documents` | Eingangsbestätigung mit Vertragszusammenfassung als PDF (OpenPDF), Download nur für Eigentümer |
| `communication` | E-Mail-Outbox mit Nachrichtenprotokoll; SMTP über `spring.mail.*`, ohne SMTP nur Protokoll |
| `privacy` | Datenexport (Art. 15/20 DSGVO) |
| `business` | Gewerbe: Anfrage ohne Konto → individuelles Angebot (PDF, netto) → Annahme online per persönlichem Link oder offline per Upload des unterschriebenen PDFs |
| `meetings` | Kunden- und Teamtermine auf eigenem Jitsi-Server; Zutritt nur per JWT (HS256), Raum offen 15 min vor bis 30 min nach dem Termin |
| `commissions` | Provisionsregeln je Distribution/Sparte/Kundengruppe, Anspruch bei Annahme, Storno bei Widerruf (Rückforderung), Abrechnung, CSV-Export |

Events: `OrderSubmitted` → (asynchron, Outbox) Übergabeaufgabe; alle Erklärungen synchron ins Audit-Log.

## Starten
```bash
docker compose up -d db                     # oder lokales PostgreSQL 16 mit DB/User "energie"
cd backend && mvn spring-boot:run           # http://localhost:8080, legt Demo-Daten an
cd frontend && npm install && npm run dev   # http://localhost:3000
```
Demo-Konten (Passwort `Demo-Zugang-2026!`): `kunde@`, `backoffice@`, `vertrieb@`, `admin@`, `freigabe@demo.local`.
Demo-Tarife sind **fiktiv**.

## Produktion
Docker-Images (ohne Root), `deploy/compose.prod.yml` mit Caddy (automatisches HTTPS), PostgreSQL, täglicher Sicherung und optional Prometheus.
Schritt für Schritt: **[docs/BETRIEB.md](docs/BETRIEB.md)** (Erststart, Jitsi, Backup/Restore, Überwachung, Updates, Sicherheitsvorfall).

### Pflicht-Konfiguration
| Variable | Zweck |
|---|---|
| `SEED_DEMO_DATA=false` | keine Demo-Konten/-Tarife |
| `IBAN_KEY` | 32-Byte-Schlüssel (Base64) für IBAN und MFA-Geheimnisse, z. B. `openssl rand -base64 32` |
| `COOKIE_SECURE=true` | Session-Cookie nur über HTTPS |
| `PUBLIC_BASE_URL` | öffentliche Adresse (Links in E-Mails/PDF) |
| `SPRING_MAIL_HOST/PORT/USERNAME/PASSWORD`, `MAIL_FROM` | SMTP (EU-Anbieter, AV-Vertrag) |
| `DB_URL/DB_USER/DB_PASSWORD` | PostgreSQL |
| `JITSI_BASE_URL`, `JITSI_APP_ID`, `JITSI_APP_SECRET` (≥ 32 Byte), `JITSI_SUBJECT` | Jitsi mit JWT-Auth (docker-jitsi-meet: `ENABLE_AUTH=1`, `AUTH_TYPE=jwt`, gleiche App-ID/Secret) |
| `server.forward-headers-strategy=native` | hinter Reverse-Proxy, damit IP-Protokoll und Anfragebegrenzung stimmen |

## Sicherheitsmerkmale
Session-Login mit CSRF-Schutz und Session-ID-Wechsel, BCrypt, Passwortregeln (≥ 12 Zeichen), Kontosperre nach 5 Fehlversuchen (15 min),
Anfragebegrenzung (Login, Registrierung, öffentliche Formulare), TOTP-Zwei-Faktor (RFC 6238, Pflicht für Mitarbeitende, Schutz vor Code-Wiederverwendung),
AES-256-GCM für IBAN und MFA-Geheimnis, Rollenprüfung serverseitig, Eigentümerprüfung für Aufträge/Dokumente,
Sicherheits-Header (CSP, HSTS, X-Frame-Options, Referrer-/Permissions-Policy), Audit-Log mit Hash-Kette.
Keine Tracking-Cookies: nur technisch notwendige Session-/CSRF-Cookies, daher kein Consent-Banner nötig (§ 25 Abs. 2 TDDDG).

## Tests
```bash
cd backend && mvn test        # benötigt DB energieportal_test (TEST_DB_URL)
scripts/smoke-test.sh         # API-Durchstich gegen laufendes Backend
node scripts/e2e.mjs          # Browser-Durchstich Privatkunden (playwright-core + Chrome)
node scripts/e2e-gewerbe.mjs  # Browser-Durchstich Gewerbe, Termin, Angebot, Provision
```

## Noch nicht enthalten (nächste Inkremente)
Vertragsübersicht/Zählerstände, Offline-Annahme auch für Privataufträge, Kalender-Einladung (ICS),
Schlüsselrotation, verteiltes Rate-Limit (mehrere Instanzen), S3-Dokumentablage, Lieferanten-API-Adapter, Keycloak/SSO.
