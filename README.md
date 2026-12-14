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
| `audit` | Unveränderliches Protokoll mit Hash-Kette (DB-Trigger verhindert UPDATE/DELETE) |

Events: `OrderSubmitted` → (asynchron, Outbox) Übergabeaufgabe; alle Erklärungen synchron ins Audit-Log.

## Starten
```bash
docker compose up -d db                     # oder lokales PostgreSQL 16 mit DB/User "energie"
cd backend && mvn spring-boot:run           # http://localhost:8080, legt Demo-Daten an
cd frontend && npm install && npm run dev   # http://localhost:3000
```
Demo-Konten (Passwort `Demo-Passwort-2026!`): `kunde@`, `backoffice@`, `vertrieb@`, `admin@`, `freigabe@demo.local`.
Demo-Tarife sind **fiktiv**. Produktion: `SEED_DEMO_DATA=false`, `IBAN_KEY` (32 Byte Base64), `COOKIE_SECURE=true`.

## Tests
```bash
cd backend && mvn test        # benötigt DB energieportal_test (TEST_DB_URL)
scripts/smoke-test.sh         # API-Durchstich gegen laufendes Backend
node scripts/e2e.mjs          # Browser-Durchstich (playwright-core + Chrome)
```

## Noch nicht enthalten (nächste Inkremente)
Widerrufs-/Kündigungsbutton (§§ 356a, 312k BGB), Vertragsbestätigung als PDF/E-Mail, Keycloak/MFA, Gewerbe-Angebote,
Termine/Jitsi, Provisionen, Vertragsübersicht, Offline-Annahme, DSGVO-Export/Löschung, Consent-Banner.
