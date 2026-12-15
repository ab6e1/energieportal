// Browser-Durchstich Inkrement 3: Gewerbe-Anfrage → Vertrieb (2FA) → Videotermin (Jitsi-Link) → Angebot versenden →
// Kunde nimmt per Link an → Provision → Admin rechnet ab.
// Aufruf: node scripts/e2e-gewerbe.mjs [Basis-URL] [Screenshot-Ordner]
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
const firma = `Bäckerei E2E ${Date.now()}`;
const kunde = `einkauf-${Date.now()}@example.org`;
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

// 1. Gewerbe-Anfrage ohne Konto
await page.goto(`${BASE}/gewerbe`);
await page.getByRole("textbox", { name: "Firma", exact: true }).fill(firma);
await page.getByRole("textbox", { name: "Ansprechpartner", exact: true }).fill("Max Einkauf");
await page.getByRole("textbox", { name: "E-Mail", exact: true }).fill(kunde);
await page.getByRole("textbox", { name: "PLZ", exact: true }).fill("47623");
await page.getByRole("textbox", { name: "Ort", exact: true }).fill("Kevelaer");
await page.getByLabel("Strom kWh/Jahr").fill("85000");
await page.getByRole("checkbox").check();
await shot("12-gewerbe-anfrage");
await page.getByRole("button", { name: "Anfrage senden" }).click();
await page.getByRole("heading", { name: "Vielen Dank." }).waitFor();

// 2. Vertrieb: Anfrage übernehmen, Termin planen, beitreten
await staffLogin("vertrieb@demo.local", "/termine");
await page.goto(`${BASE}/vertrieb`);
await page.getByRole("link", { name: firma }).click();
await page.getByRole("heading", { name: firma }).waitFor();
await page.getByRole("button", { name: "Übernehmen" }).click();
await page.getByText("Sie", { exact: true }).waitFor();
await page.getByRole("button", { name: "Termin planen" }).click();
// Browser läuft in Europe/Berlin: Startzeit in dieser Zone eingeben (in 5 Minuten, Raum ist damit schon offen).
const local = new Date(Date.now() + 5 * 60e3).toLocaleString("sv-SE", { timeZone: "Europe/Berlin" }).replace(" ", "T").slice(0, 16);
await page.getByLabel("Beginn").fill(local);
await page.getByRole("button", { name: "Termin anlegen und einladen" }).click();
await page.getByRole("button", { name: "Beitreten" }).waitFor();
const [popup] = await Promise.all([page.waitForEvent("popup"), page.getByRole("button", { name: "Beitreten" }).click()]);
const jitsiUrl = popup.url();
await popup.close();
if (!/\/ep-[a-z0-9]{20}\?jwt=[\w-]+\.[\w-]+\.[\w-]+$/.test(jitsiUrl)) throw new Error("Unerwarteter Jitsi-Link: " + jitsiUrl);

// 3. Angebot anlegen und versenden
await page.getByRole("textbox", { name: "Lieferant", exact: true }).fill("Demo-Lieferant GmbH (fiktiv)");
await page.getByRole("textbox", { name: "Arbeitspreis ct/kWh netto", exact: true }).fill("24,9");
await page.getByRole("textbox", { name: "Grundpreis €/Monat netto", exact: true }).fill("89");
await page.getByRole("button", { name: "Angebot anlegen" }).click();
await page.getByRole("button", { name: "Versenden" }).click();
await page.getByText("Versendet", { exact: true }).waitFor();
await shot("13-vertrieb-anfrage-angebot");

// 4. Gast-Ansicht des Termins und Angebot per Link annehmen (neuer, nicht angemeldeter Kontext)
const mails = sql(`select text from communication.nachricht where empfaenger='${kunde}' order by created_at`);
const offerToken = mails.match(/\/angebot\/([\w-]{40,})/)[1];
const meetingToken = mails.match(/\/termin\/([\w-]{40,})/)[1];
const guest = await browser.newContext({ viewport: { width: 1280, height: 900 }, locale: "de-DE", timezoneId: "Europe/Berlin" });
const gp = await guest.newPage();
await gp.goto(`${BASE}/termin/${meetingToken}`);
await gp.getByRole("button", { name: "Jetzt beitreten" }).waitFor();
await gp.screenshot({ path: `${SHOTS}/14-termin-gast.png`, fullPage: true });
await gp.goto(`${BASE}/angebot/${offerToken}`);
await gp.getByRole("heading", { name: /Ihr Angebot AN-/ }).waitFor();
await gp.getByRole("textbox", { name: "Ihr vollständiger Name" }).fill("Max Einkauf");
await gp.getByRole("checkbox").check();
await gp.screenshot({ path: `${SHOTS}/15-angebot-kunde.png`, fullPage: true });
await gp.getByRole("button", { name: "Angebot verbindlich annehmen" }).click();
await gp.getByRole("heading", { name: "Angebot angenommen" }).waitFor();
await guest.close();

// 5. Provision beim Vertrieb
await page.goto(`${BASE}/provisionen`);
await page.locator("tr", { hasText: "Gewerbe" }).first().waitFor({ timeout: 15000 });
await shot("16-provisionen-vertrieb");
await page.getByRole("button", { name: "Abmelden" }).click();

// 6. Admin: Regeln und Abrechnung
await staffLogin("admin@demo.local", "/admin/provisionen");
await page.goto(`${BASE}/admin/provisionen`);
await page.getByRole("heading", { name: "Provisionsregeln" }).waitFor();
await shot("17-provisionsregeln");
await page.goto(`${BASE}/provisionen`);
const row = page.locator("tr", { hasText: "Gewerbe" }).first();
await row.getByRole("checkbox").check();
await page.getByLabel("Abrechnungsreferenz (Gutschrift-Nr.)").fill("GS-2026-12-E2E");
await page.getByRole("button", { name: /als abgerechnet markieren/ }).click();
await page.getByText("GS-2026-12-E2E").first().waitFor();
await shot("18-provisionen-admin");
console.log("E2E Gewerbe OK", firma, jitsiUrl.split("?")[0]);
await browser.close();
