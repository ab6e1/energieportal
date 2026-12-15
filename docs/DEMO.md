# Demo-Leitfaden für die Pilotvorstellung (ca. 20 Minuten)

Alle Demo-Daten sind **fiktiv** (Tarife, Lieferant, Provisionssätze). Passwort aller Demo-Konten: `Demo-Zugang-2026!`.
Personal-Konten verlangen beim ersten Login die Einrichtung der Zwei-Faktor-Anmeldung (Authenticator-App bereithalten).

## Vorbereitung (am Vortag)
1. Stack starten (`docs/BETRIEB.md`) oder lokal: Backend `mvn spring-boot:run`, Frontend `npm run dev`.
2. Mit `vertrieb@demo.local`, `backoffice@demo.local` und `admin@demo.local` einmal anmelden und 2FA einrichten.
3. Zwei Browserfenster vorbereiten: normal (Personal) und privat (Kunde).
4. Optional: `node scripts/e2e-offline.mjs` einmal laufen lassen, damit Listen nicht leer sind.

## Ablauf
| Min. | Rolle | Was zeigen | Kernaussage |
|---|---|---|---|
| 0–4 | Kunde | `/tarife`: PLZ 47623, 3.500 kWh, Tarif wählen, Auftrag bis „Prüfen“ | Vollständige Pflichtangaben, nichts vorausgewählt |
| 4–9 | Vertrieb | `/vertrieb/auftraege`: Auftrag anlegen, Formular-PDF laden, Scan hochladen, einreichen | Hausbesuch/Messe ohne Medienbruch |
| 9–11 | Kunde | Einladungsmail (Back-Office → Nachrichten), Passwort setzen, `/konto` mit Statusverlauf | Kunde sieht jederzeit den Stand |
| 11–14 | Back-Office | `/backoffice`: Auftrag öffnen, Kopierhilfe fürs Partnerportal, Auftragsnummer eintragen, Annahme | Heute manuell, morgen per Adapter |
| 14–16 | Kunde | Footer: „Verträge hier kündigen“ ohne Login | § 312k BGB erfüllt |
| 16–18 | Vertrieb | `/gewerbe` Anfrage → Angebot → Annahme per Link; `/provisionen` | Gewerbe und Provision im selben System |
| 18–20 | – | Folien „Was wir brauchen“ und „Pilotstart“ | API/Importformat, Datenschutzrolle, Tarifdaten |

## Fragen, die kommen können
- **Wer ist Vertragspartner?** Der Lieferant. Wir vermitteln; Zahlungen laufen direkt an die Distribution.
- **Wo liegen die Daten?** Auf eigenem Server in Deutschland (Hosting-Anbieter festlegen), IBAN verschlüsselt, tägliche Sicherung mit getesteter Wiederherstellung.
- **Video?** Eigener Jitsi-Server, keine Aufzeichnung.
- **Was fehlt bis zum Livegang?** Finale Rechtstexte, echte Tarifdaten, Klärung der Datenschutzrolle, Hosting.
