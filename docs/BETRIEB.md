# Betriebshandbuch Energieportal

Stand: Inkrement 4. Zielumgebung: ein Linux-Server in Deutschland mit Docker Engine und Compose-Plugin.

## 1. Voraussetzungen
- Server (z. B. 4 vCPU, 8 GB RAM, 80 GB SSD) bei einem Hoster mit Standort Deutschland und AV-Vertrag (Art. 28 DSGVO).
- DNS: `portal.<domain>` und `meet.<domain>` zeigen auf den Server bzw. den Jitsi-Server. Offen sind nur die Ports 80 und 443 (TCP/UDP), dazu SSH.
- SMTP-Konto bei einem EU-Anbieter mit AV-Vertrag, mit SPF, DKIM und DMARC für die Absenderdomain.

## 2. Erststart
```bash
cd deploy
cp .env.example .env && chmod 600 .env    # Werte setzen; IBAN_KEY und DB_PASSWORD zusätzlich im Passwortsafe sichern
docker compose -f compose.prod.yml up -d --build
docker compose -f compose.prod.yml ps     # alle Dienste "healthy"
```
- Beim ersten Start wird das Konto aus `INITIAL_ADMIN_EMAIL`/`INITIAL_ADMIN_PASSWORD` angelegt. Danach anmelden, die Zwei-Faktor-Anmeldung einrichten, beide Zeilen aus `.env` löschen und `up -d` erneut ausführen.
- Im Admin-Bereich als Nächstes: Distribution anlegen, Tarife erfassen und vom zweiten Admin freigeben lassen (Vier-Augen-Prinzip), Provisionsregeln aus dem Vertriebspartnervertrag eintragen, Mitarbeitende anlegen.
- Caddy holt die TLS-Zertifikate automatisch von Let's Encrypt (DNS muss vorher stimmen).

## 3. Videokonferenz (Jitsi, selbst gehostet)
Jitsi läuft auf einem eigenen Server und wird mit [docker-jitsi-meet](https://github.com/jitsi/docker-jitsi-meet) betrieben. In dessen `.env` setzen:
```
PUBLIC_URL=https://meet.<domain>
ENABLE_AUTH=1
AUTH_TYPE=jwt
JWT_APP_ID=energieportal          # = JITSI_APP_ID
JWT_APP_SECRET=<geheim>           # = JITSI_APP_SECRET, mindestens 32 Zeichen
ENABLE_GUESTS=0
```
Ohne gültiges Token vom Portal kommt niemand in einen Raum. Ein Token gilt ab 15 Minuten vor Beginn bis 30 Minuten nach dem Ende, die Raumnamen sind zufällig. Aufgezeichnet wird nicht (kein Jibri installieren).

## 4. Datensicherung
- Der Dienst `backup` sichert täglich um `BACKUP_AT` per `pg_dump` (Custom-Format, mit Prüfsumme) in das Volume `backups` und behält die Sicherungen `BACKUP_KEEP_DAYS` Tage. Alle Dokumente (PDFs) liegen in der Datenbank und sind damit mitgesichert.
- **Kopie außer Haus (Pflicht):** Das Volume täglich verschlüsselt auf einen zweiten Standort kopieren, z. B. mit `restic` zu einem S3-Speicher in der EU.
- Sofortsicherung: `docker compose -f compose.prod.yml exec backup bash /backup.sh once`
- **Wiederherstellung** (in eine leere Datenbank):
  ```bash
  docker compose -f compose.prod.yml stop backend
  docker compose -f compose.prod.yml exec db psql -U energie -d postgres -c "DROP DATABASE energieportal" -c "CREATE DATABASE energieportal"
  docker compose -f compose.prod.yml exec backup bash /backup.sh restore /backups/<datei>.dump
  docker compose -f compose.prod.yml start backend
  ```
- Die Wiederherstellung mindestens einmal im Quartal auf einem Testsystem üben und das Ergebnis protokollieren.
- **`IBAN_KEY` nie verlieren:** Ohne diesen Schlüssel sind die gespeicherten IBANs und MFA-Geheimnisse nicht mehr lesbar. Er gehört getrennt von den Sicherungen in den Passwortsafe.

## 5. Überwachung
- Health und Metriken laufen nur intern auf Port 8081 (`/actuator/health`, `/actuator/prometheus`), von außen gibt es darauf keinen Zugriff.
- Optional starten: `docker compose -f compose.prod.yml --profile monitoring up -d`. Prometheus ist dann nur lokal erreichbar (`ssh -L 9090:localhost:9090 server`). Die Alarmregeln stehen in `monitoring/alerts.yml`: Backend nicht erreichbar, viele 5xx-Fehler, Verdacht auf Brute-Force, Datenbank-Pool erschöpft, Speicher knapp.
- Die Logs werden als JSON (ECS) auf stdout geschrieben: `docker compose -f compose.prod.yml logs -f backend`.
- Fachlich prüfen: Unter „Erklärungen“ täglich überfällige Kündigungsbestätigungen kontrollieren (Wochenfrist nach § 41b Abs. 1 EnWG). Unter „Nachrichten“ fehlgeschlagene E-Mails prüfen.

## 6. Updates
```bash
git pull   # bzw. neues Release-Archiv entpacken
docker compose -f compose.prod.yml exec backup bash /backup.sh once
docker compose -f compose.prod.yml up -d --build
```
Die Datenbankmigrationen (Flyway) laufen beim Start automatisch. Schlägt eine fehl, startet das Backend nicht, und die Sicherung von vorher wird wiederhergestellt. Basis-Images (`postgres:16`, `caddy:2`, Temurin, Node) monatlich aktualisieren: `docker compose pull && up -d --build`.

## 7. Sicherheitsvorfall
1. Betroffene Konten über „Benutzer“ sperren. Bei Verdacht auf kompromittierte Schlüssel `JITSI_APP_SECRET` wechseln und die Passwörter zurücksetzen.
2. Die Integrität des Audit-Logs prüfen: `GET /api/admin/audit/verify`.
3. Eine Verletzung des Schutzes personenbezogener Daten binnen 72 Stunden an die Aufsichtsbehörde melden (Art. 33 DSGVO) und gegebenenfalls die Betroffenen benachrichtigen (Art. 34 DSGVO). Je nach Vertrag sind auch die Distribution bzw. der Lieferant zu informieren.
