// Browser-Durchstich Inkrement 5 (Pilotreife): Vertrieb erfasst Auftrag (2FA) → Formular-PDF → Kunde unterschreibt auf Papier →
// Scan hochladen → Einreichung → Kunde aktiviert Konto per Einladungslink → Kundenkonto mit Statusverlauf.
// Aufruf: node scripts/e2e-offline.mjs [Basis-URL] [Screenshot-Ordner]
// Die Links aus den E-Mails liest das Skript aus der Outbox-Tabelle (lokale Entwicklungsdatenbank, kein SMTP).
import { chromium } from "playwright-core";
import crypto from "node:crypto";
import fs from "node:fs";
import { execFileSync } from "node:child_process";

const BASE = process.argv[2] ?? "http://localhost:3000";
const SHOTS = process.argv[3] ?? "/tmp/shots";
const PW = "Demo-Zugang-2026!";
fs.mkdirSync(SHOTS, { recursive: true });
const browser = await chromium.launch({ executablePath: process.env.CHROME ?? "/usr/bin/google-chrome", args: ["--no-sandbox"] });
const ctx = await browser.newContext({ viewport: { width: 1280, height: 900 }, locale: "de-DE", timezoneId: "Europe/Berlin", acceptDownloads: true });
// Der Jitsi-Server ist in der Testumgebung nicht erreichbar: Aufrufe abfangen, der signierte Link wird geprüft.
await ctx.route(/^https:\/\/meet\./, (r) => r.fulfill({ contentType: "text/html", body: "<h1>Jitsi (Test-Stub)</h1>" }));
let page = await ctx.newPage();
const shot = (n) => page.screenshot({ path: `${SHOTS}/${n}.png`, fullPage: true });
const kunde = `erika.e2e-${Date.now()}@example.org`;
const sql = (q) => execFileSync("psql", ["-h", "localhost", "-U", "energie", "energieportal", "-tAc", q], { env: { ...process.env, PGPASSWORD: "energie" } }).toString().trim();

function totp(secret) {
  const a = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"; let bits = 0, buf = 0; const out = [];
  for (const c of secret) { buf = (buf << 5) | a.indexOf(c); bits += 5; if (bits >= 8) { out.push((buf >> (bits - 8)) & 0xff); bits -= 8; } }
  const msg = Buffer.alloc(8); msg.writeBigUInt64BE(BigInt(Math.floor(Date.now() / 30000)));
  const h = crypto.createHmac("sha1", Buffer.from(out)).update(msg).digest();
  const o = h[19] & 0xf;
  return String((h.readUInt32BE(o) & 0x7fffffff) % 1_000_000).padStart(6, "0");
}

async function staffLogin(mail, next) {
  await page.goto(`${BASE}/anmelden?next=${next}`);
  await page.getByLabel("E-Mail").fill(mail);
  await page.getByLabel("Passwort").fill(PW);
  await page.getByRole("button", { name: "Anmelden" }).click();
  const store = `${SHOTS}/.mfa-${mail}`;
  const setup = page.getByRole("heading", { name: "Zwei-Faktor-Anmeldung einrichten" });
  const verify = page.getByRole("heading", { name: "Bestätigungscode" });
  await setup.or(verify).waitFor();
  if (await setup.isVisible()) {
    const secret = await page.getByTestId("mfa-secret").innerText();
    fs.writeFileSync(store, secret);
    await page.getByLabel("Code aus der App").fill(totp(secret));
  } else {
    await page.waitForTimeout(31000);
    await page.getByLabel("Code", { exact: true }).fill(totp(fs.readFileSync(store, "utf8").trim()));
  }
  await page.getByRole("button", { name: "Bestätigen" }).click();
  await page.waitForURL((u) => u.pathname === next);
}


const field = (label) => page.locator("label.field").filter({ has: page.locator("span:first-child", { hasText: new RegExp(`^${label}( \\*)?$`) }) }).locator("input, select");
const inDays = (n) => new Date(Date.now() + n * 864e5).toISOString().slice(0, 10);

// 1. Vertrieb meldet sich an und legt einen Auftrag an
await staffLogin("vertrieb@demo.local", "/vertrieb/auftraege");
await field("Postleitzahl").fill("47623");
await field("Jahresverbrauch \\(kWh\\)").fill("3200");
await page.getByRole("button", { name: "Tarife suchen" }).click();
await page.getByRole("radio").first().check();
await field("Anrede").selectOption("Frau");
await field("Vorname").fill("Erika");
await field("Nachname").fill("Musterfrau");
await field("E-Mail des Kunden").fill(kunde);
await shot("20-vertrieb-neuer-auftrag");
await page.getByRole("button", { name: "Auftrag anlegen" }).click();
await page.waitForURL(/\/vertrieb\/auftraege\/[0-9a-f-]{36}$/);

// 2. Angaben vervollständigen
await field("Geburtsdatum").fill("1980-04-12");
await field("Straße").fill("Hauptstraße");
await field("Hausnummer").fill("12");
await field("Ort").fill("Kevelaer");
await field("Kontoinhaber").fill("Erika Musterfrau");
await field("IBAN").fill("DE89370400440532013000");
await field("Wunschtermin").fill(inDays(35));
await field("Bisheriger Lieferant").fill("Stadtwerke Beispiel");
await field("Zählernummer").fill("1ESY1160512345");
await page.getByRole("button", { name: "Speichern" }).click();
await page.getByText("Gespeichert.").waitFor();
await shot("21-vertrieb-auftrag-vollstaendig");

// 3. Formular herunterladen (der Test nutzt es zugleich als „Scan“)
const [dl] = await Promise.all([page.waitForEvent("download"), page.getByRole("link", { name: /Auftragsformular/ }).click()]);
const formPath = `${SHOTS}/auftragsformular-beispiel.pdf`;
await dl.saveAs(formPath);
if (!fs.readFileSync(formPath).subarray(0, 5).equals(Buffer.from("%PDF-"))) throw new Error("Formular ist kein PDF");

// 4. Kreuze übernehmen, Unterschrift erfassen, Scan hochladen
for (const box of await page.locator("fieldset label.check").filter({ hasText: "(Pflicht)" }).all()) await box.locator("input").check();
await field("Unterschrieben von").fill("Erika Musterfrau");
await page.locator('input[type="file"]').setInputFiles(formPath);
await shot("22-vertrieb-offline-abschluss");
await page.getByRole("button", { name: "Auftrag einreichen" }).click();
await page.getByText("Auftrag eingereicht.").waitFor();
await page.getByText("Unterschrift auf Papier").waitFor();
await shot("23-vertrieb-eingereicht");

// 5. Kunde: Einladung aus der Outbox, Passwort setzen, anmelden
let invite = "";
for (let i = 0; i < 20 && !invite; i++) {
  invite = sql(`select text from communication.nachricht where empfaenger='${kunde}' and text like '%einladung=1%' order by created_at desc limit 1`);
  if (!invite) await new Promise((r) => setTimeout(r, 500));
}
const link = invite.match(/https?:\/\/\S+\/passwort-neu\?token=[\w-]+&einladung=1/)[0];
await ctx.clearCookies();
await page.goto(link.replace(/^https?:\/\/[^/]+/, BASE));
await shot("24-kunde-konto-aktivieren");
await field("Neues Passwort").fill("Blaue-Tanne-Kevelaer-49");
await field("Passwort wiederholen").fill("Blaue-Tanne-Kevelaer-49");
await page.getByRole("button", { name: "Passwort speichern" }).click();
await page.getByText("Ihr Passwort ist gespeichert.").waitFor();
await page.goto(`${BASE}/anmelden`);
await page.getByLabel("E-Mail").fill(kunde);
await page.getByLabel("Passwort").fill("Blaue-Tanne-Kevelaer-49");
await page.getByRole("button", { name: "Anmelden" }).click();
await page.waitForURL((u) => u.pathname === "/konto");
await page.getByRole("list", { name: "Statusverlauf" }).waitFor();
await page.getByText("Auftrag unterschrieben (Papier)").waitFor();
await shot("25-kunde-konto-statusverlauf");

// 6. Öffentliche Seiten
for (const p of ["passwort-vergessen", "impressum", "datenschutz", "barrierefreiheit"]) {
  await page.goto(`${BASE}/${p}`);
  await page.getByRole("heading", { level: 1 }).waitFor();
}
await page.goto(`${BASE}/impressum`); await shot("26-impressum-vorlage");
console.log("E2E Offline-Abschluss OK:", kunde);
await browser.close();
