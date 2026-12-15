import type { Metadata } from "next";
import { LegalDraft, Ph } from "@/components/LegalDraft";

export const metadata: Metadata = { title: "Datenschutzhinweise – Energieportal" };

// Informationen nach Art. 13 DSGVO. Gliederung entspricht den Verarbeitungen, die die Plattform tatsächlich durchführt.
export default function Page() {
  return (
    <article className="legal" style={{ maxWidth: 760 }}>
      <h1>Datenschutzhinweise</h1>
      <LegalDraft />
      <h2>1. Verantwortlicher</h2>
      <p><Ph>Firma, Anschrift, E-Mail</Ph>. Datenschutzbeauftragte/r: <Ph>Name und Kontakt, falls benannt (Art. 37 DSGVO, § 38 BDSG)</Ph>.</p>
      <h2>2. Welche Daten wir verarbeiten und wozu</h2>
      <ul>
        <li><strong>Kundenkonto</strong>: Name, E-Mail, Passwort (nur als Hash). Zweck: Vertragsanbahnung und -verwaltung. Rechtsgrundlage: Art. 6 Abs. 1 lit. b DSGVO.</li>
        <li><strong>Auftrag</strong>: Anschrift, Geburtsdatum, Kontakt, Zähler- und Marktlokationsdaten, Bankverbindung (IBAN verschlüsselt gespeichert). Zweck: Vermittlung und Übermittlung an den Lieferanten. Rechtsgrundlage: Art. 6 Abs. 1 lit. b DSGVO.</li>
        <li><strong>Unterschriebene Formulare und Bestätigungen</strong> (PDF): Nachweis des Vertragsschlusses. Rechtsgrundlage: Art. 6 Abs. 1 lit. b und c DSGVO.</li>
        <li><strong>Gewerbeanfragen und Termine</strong>: Firmen- und Kontaktdaten, Verbrauchswerte; Videotermine über einen selbst betriebenen Jitsi-Server ohne Aufzeichnung. Rechtsgrundlage: Art. 6 Abs. 1 lit. b DSGVO.</li>
        <li><strong>Sicherheit</strong>: Anmeldeversuche, IP-Adresse bei Erklärungen und Bestellungen, revisionssicheres Protokoll. Rechtsgrundlage: Art. 6 Abs. 1 lit. c und f DSGVO (Nachweis, Missbrauchsabwehr).</li>
        <li><strong>Werbung</strong> per E-Mail oder Telefon nur mit Einwilligung (Art. 6 Abs. 1 lit. a DSGVO, § 7 UWG), jederzeit widerruflich.</li>
      </ul>
      <h2>3. Empfänger</h2>
      <p>Der im Auftrag genannte Energielieferant bzw. die Distribution (<Ph>Rolle: eigenständig Verantwortlicher oder Auftragsverarbeitung – vertraglich klären</Ph>); Hosting-Dienstleister <Ph>Name, Sitz, AV-Vertrag nach Art. 28 DSGVO</Ph>; E-Mail-Versand <Ph>Anbieter</Ph>. Eine Übermittlung in Drittländer findet <Ph>nicht</Ph> statt.</p>
      <h2>4. Speicherdauer</h2>
      <p>Kontodaten bis zur Löschung des Kontos; Vertrags- und Abrechnungsunterlagen bis zum Ablauf der handels- und steuerrechtlichen Aufbewahrungsfristen (§ 257 HGB, § 147 AO: 6 bzw. 8 Jahre <Ph>prüfen</Ph>). Danach werden die Daten gelöscht; bis dahin sind sie gesperrt.</p>
      <h2>5. Cookies</h2>
      <p>Wir setzen nur technisch notwendige Cookies (Sitzung, Schutz vor Cross-Site-Request-Forgery). Dafür ist keine Einwilligung erforderlich (§ 25 Abs. 2 Nr. 2 TDDDG). Es gibt kein Tracking und keine Analyse-Dienste.</p>
      <h2>6. Ihre Rechte</h2>
      <p>Auskunft (Art. 15), Berichtigung (Art. 16), Löschung (Art. 17), Einschränkung (Art. 18), Datenübertragbarkeit (Art. 20), Widerspruch (Art. 21) und Widerruf von Einwilligungen (Art. 7 Abs. 3 DSGVO). Datenkopie und Löschantrag können Sie direkt in Ihrem Kundenkonto auslösen. Beschwerderecht bei einer Aufsichtsbehörde (Art. 77 DSGVO), z. B. <Ph>zuständige Landesbehörde</Ph>.</p>
      <h2>7. Pflicht zur Bereitstellung</h2>
      <p>Ohne die als Pflichtfeld gekennzeichneten Angaben kann der Liefervertrag nicht vermittelt werden.</p>
      <p className="small muted">Stand: <Ph>Datum</Ph></p>
    </article>
  );
}
