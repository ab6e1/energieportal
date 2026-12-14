// Browser-Durchstich: Registrierung → Tarifsuche → Bestellung → Back-Office-Übergabe → Annahme.
// Aufruf: node scripts/e2e.mjs [Basis-URL] [Screenshot-Ordner]  (benötigt playwright-core und Chrome)
import { chromium } from "playwright-core";

const BASE = process.argv[2] ?? "http://localhost:3000";
const SHOTS = process.argv[3] ?? "/tmp/shots";
const PW = "Demo-Passwort-2026!";
const browser = await chromium.launch({ executablePath: process.env.CHROME ?? "/usr/bin/google-chrome", args: ["--no-sandbox"] });
const ctx = await browser.newContext({ viewport: { width: 1280, height: 900 }, locale: "de-DE" });
const page = await ctx.newPage();
page.on("pageerror", (e) => console.error("PAGE ERROR", e.message));
const shot = (n) => page.screenshot({ path: `${SHOTS}/${n}.png`, fullPage: true });
const email = `e2e-${Date.now()}@example.org`;

await page.goto(`${BASE}/registrieren?next=/`);
await page.getByLabel("Vorname").fill("Erika");
await page.getByLabel("Nachname").fill("Musterfrau");
await page.getByLabel("E-Mail").fill(email);
await page.getByLabel("Passwort").fill(PW);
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
await page.getByLabel("Vorname").fill("Erika");
await page.getByLabel("Nachname").fill("Musterfrau");
await page.getByLabel("Straße").fill("Hauptstraße");
await page.getByLabel("Hausnummer").fill("1");
await page.getByRole("textbox", { name: "Ort", exact: true }).fill("Kevelaer");
await shot("02-vertragspartner");
await page.getByRole("button", { name: "Weiter" }).click();
await page.getByLabel("E-Mail").fill(email);
await page.getByRole("button", { name: "Weiter" }).click();
await page.getByLabel("Kontoinhaber").fill("Erika Musterfrau");
await page.getByLabel("IBAN").fill("DE89 3704 0044 0532 0130 00");
await page.getByRole("button", { name: "Weiter" }).click();
const in30 = new Date(Date.now() + 30 * 864e5).toISOString().slice(0, 10);
await page.getByLabel("Gewünschter Lieferbeginn").fill(in30);
await page.getByLabel("Marktlokations-ID (MaLo-ID)").fill("41373559241");
await page.getByLabel("Bisheriger Lieferant").fill("Stadtwerke Beispiel");
await shot("03-lieferbeginn");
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
await page.getByText("Eingereicht").waitFor();
await shot("05-meine-auftraege");

// Back-Office
await page.getByRole("button", { name: "Abmelden" }).click();
await page.goto(`${BASE}/anmelden?next=/backoffice`);
await page.getByLabel("E-Mail").fill("backoffice@demo.local");
await page.getByLabel("Passwort").fill(PW);
await page.getByRole("button", { name: "Anmelden" }).click();
await page.waitForURL(/\/backoffice/);
await page.waitForTimeout(1000);
await page.reload();
const row = page.locator("tr", { hasText: "Erika Musterfrau" }).first();
await row.getByRole("link", { name: "Öffnen" }).click();
await page.getByRole("heading", { name: /Übergabe an/ }).waitFor();
await shot("06-kopierhilfe");
await page.getByLabel("Auftragsnummer im Partnerportal").fill("PC-E2E-1");
await page.getByRole("button", { name: "Als übertragen markieren" }).click();
await page.getByRole("button", { name: "Angenommen" }).click();
await page.getByText("Status:").waitFor();

// Admin
await page.getByRole("button", { name: "Abmelden" }).click();
await page.goto(`${BASE}/anmelden?next=/admin/tarife`);
await page.getByLabel("E-Mail").fill("admin@demo.local");
await page.getByLabel("Passwort").fill(PW);
await page.getByRole("button", { name: "Anmelden" }).click();
await page.getByRole("heading", { name: "Tarifpflege" }).waitFor();
await page.getByText("FREIGEGEBEN").first().waitFor();
await shot("07-tarifpflege");
console.log("E2E OK", email);
await browser.close();
