// Browser-Durchstich: Registrierung → Bestellung → PDF → Widerruf → Kündigung ohne Login →
// Back-Office mit Zwei-Faktor-Einrichtung → Übergabe → Erklärung erledigen → Admin.
// Aufruf: node scripts/e2e.mjs [Basis-URL] [Screenshot-Ordner]  (benötigt playwright-core und Chrome)
import { chromium } from "playwright-core";
import crypto from "node:crypto";
import fs from "node:fs";

const BASE = process.argv[2] ?? "http://localhost:3000";
const SHOTS = process.argv[3] ?? "/tmp/shots";
const PW = "Demo-Zugang-2026!";
const browser = await chromium.launch({ executablePath: process.env.CHROME ?? "/usr/bin/google-chrome", args: ["--no-sandbox"] });
const ctx = await browser.newContext({ viewport: { width: 1280, height: 900 }, locale: "de-DE", acceptDownloads: true });
const page = await ctx.newPage();
page.on("pageerror", (e) => console.error("PAGE ERROR", e.message));
const shot = (n) => page.screenshot({ path: `${SHOTS}/${n}.png`, fullPage: true });
const email = `e2e-${Date.now()}@example.org`;
const box = (name) => page.getByRole("textbox", { name, exact: true });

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
  const store = `${SHOTS}/.mfa-${mail}`; // Testgeheimnis für Folgeläufe (nur lokale Demo-Konten)
  const setup = page.getByRole("heading", { name: "Zwei-Faktor-Anmeldung einrichten" });
  const verify = page.getByRole("heading", { name: "Bestätigungscode" });
  await setup.or(verify).waitFor();
  if (await setup.isVisible()) {
    const secret = await page.getByTestId("mfa-secret").innerText();
    fs.writeFileSync(store, secret);
    await shot(`mfa-einrichtung-${mail.split("@")[0]}`);
    await page.getByLabel("Code aus der App").fill(totp(secret));
  } else {
    await page.waitForTimeout(31000); // jeder Code ist nur einmal gültig (Schutz vor Wiederverwendung)
    await page.getByLabel("Code", { exact: true }).fill(totp(fs.readFileSync(store, "utf8").trim()));
  }
  await page.getByRole("button", { name: "Bestätigen" }).click();
  await page.waitForURL((u) => u.pathname === next);
}

// 1. Registrierung und Bestellung
await page.goto(`${BASE}/registrieren?next=/`);
await box("Vorname").fill("Erika");
await box("Nachname").fill("Musterfrau");
await page.getByLabel("E-Mail").fill(email);
await page.getByLabel("Passwort").fill("Sonnenblume-Kevelaer-42");
await page.getByRole("button", { name: "Registrieren" }).click();
await page.waitForURL(`${BASE}/`);
await page.getByLabel("Postleitzahl").fill("47623");
await page.getByRole("button", { name: "Tarife anzeigen" }).click();
await page.getByRole("heading", { name: /Tarife für 47623/ }).waitFor();
await shot("01-tarifvergleich");
await page.getByRole("link", { name: "Auswählen" }).first().click();
await page.getByRole("heading", { name: "Vertrag abschließen" }).waitFor();
await page.getByLabel("Anrede").selectOption("Frau");
await page.getByLabel("Geburtsdatum").fill("1985-05-05");
await box("Vorname").fill("Erika");
await box("Nachname").fill("Musterfrau");
await box("Straße").fill("Hauptstraße");
await box("Hausnummer").fill("1");
await box("Ort").fill("Kevelaer");
await page.getByRole("button", { name: "Weiter" }).click();
await page.getByLabel("E-Mail").fill(email);
await page.getByRole("button", { name: "Weiter" }).click();
await page.getByLabel("Kontoinhaber").fill("Erika Musterfrau");
await page.getByLabel("IBAN").fill("DE89 3704 0044 0532 0130 00");
await page.getByRole("button", { name: "Weiter" }).click();
await page.getByLabel("Gewünschter Lieferbeginn").fill(new Date(Date.now() + 30 * 864e5).toISOString().slice(0, 10));
await page.getByLabel("Marktlokations-ID (MaLo-ID)").fill("41373559241");
await page.getByLabel("Bisheriger Lieferant").fill("Stadtwerke Beispiel");
await page.getByRole("button", { name: "Weiter" }).click();
await page.getByRole("heading", { name: "Zusammenfassung" }).waitFor();
const orderBtn = page.getByRole("button", { name: "Zahlungspflichtig bestellen" });
if (!(await orderBtn.isDisabled())) throw new Error("Bestellbutton müsste vor den Erklärungen deaktiviert sein");
for (const t of [/Allgemeinen Geschäftsbedingungen/, /Datenschutzhinweise/, /Widerrufsbelehrung gelesen/, /bevollmächtige/, /SEPA-Lastschriftmandat/])
  await page.getByLabel(t).check();
await page.getByLabel("Unterschrift: vollständiger Name").fill("Erika Musterfrau");
await shot("04-pruefen-und-bestellen");
await orderBtn.click();
await page.waitForURL(/\/konto/);
await page.getByRole("link", { name: "Herunterladen", exact: true }).first().waitFor({ timeout: 15000 });
const kennung = (await page.locator("code", { hasText: /^EP-/ }).first().innerText()).trim();
await shot("05-konto-mit-dokument");
const dl = await Promise.all([page.waitForEvent("download"), page.getByRole("link", { name: "Herunterladen", exact: true }).first().click()]);
await dl[0].saveAs(`${SHOTS}/auftragsbestaetigung.pdf`);

// 2. Widerruf aus dem Konto (§ 356a BGB)
await page.getByRole("link", { name: /^Widerrufen/ }).first().click();
await page.getByRole("heading", { name: "Vertrag widerrufen" }).waitFor();
await page.getByRole("button", { name: "Weiter" }).click();
await page.getByRole("button", { name: "Widerruf bestätigen" }).click();
await page.getByRole("heading", { name: "Widerruf eingegangen" }).waitFor();
await shot("06-widerruf-eingangsbestaetigung");
await page.getByRole("button", { name: "Abmelden" }).click();

// 3. Kündigung ohne Anmeldung über den Footer-Button (§ 312k BGB)
await page.goto(`${BASE}/`);
await page.getByRole("link", { name: "Verträge hier kündigen" }).click();
await page.getByRole("heading", { name: "Verträge kündigen" }).waitFor();
await box("Ihr Name").fill("Max Beispiel");
await box("Lieferanschrift (falls keine Vertragskennung)").fill("Musterweg 2, 47623 Kevelaer");
await page.getByLabel("E-Mail für die Kündigungsbestätigung").fill("max@example.org");
await shot("07-kuendigung-bestaetigungsseite");
await page.getByRole("button", { name: "Jetzt kündigen" }).click();
await page.getByRole("heading", { name: "Kündigung eingegangen" }).waitFor();
await shot("08-kuendigung-eingangsbestaetigung");

// 4. Back-Office mit Pflicht-2FA
await staffLogin("backoffice@demo.local", "/backoffice");
await page.locator("tr", { hasText: "Erika Musterfrau" }).first().getByRole("link", { name: "Öffnen" }).click();
await page.getByRole("heading", { name: /Übergabe an/ }).waitFor();
await page.getByLabel("Auftragsnummer im Partnerportal").fill("PC-E2E-1");
await page.getByRole("button", { name: "Als übertragen markieren" }).click();
await page.getByText("Rückmeldung der Distribution").waitFor();
await page.goto(`${BASE}/backoffice/erklaerungen`);
const card = page.locator("article", { hasText: kennung }).first();
await card.waitFor();
await shot("09-backoffice-erklaerungen");
await card.getByRole("button", { name: "Erledigt und Kunde informieren" }).click();
await card.getByText("erledigt", { exact: true }).waitFor();
await page.goto(`${BASE}/backoffice/nachrichten`);
await page.getByText(`Ihr Auftrag ${kennung} ist eingegangen`).waitFor();
await shot("10-nachrichtenprotokoll");
await page.getByRole("button", { name: "Abmelden" }).click();

// 5. Admin
await staffLogin("admin@demo.local", "/admin/benutzer");
await page.getByRole("heading", { name: "Benutzerverwaltung" }).waitFor();
await shot("11-benutzerverwaltung");
console.log("E2E OK", email, kennung);
await browser.close();
