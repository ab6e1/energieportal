import type { Metadata } from "next";
import { LegalDraft, Ph } from "@/components/LegalDraft";

export const metadata: Metadata = { title: "Impressum – Energieportal" };

// Pflichtangaben nach § 5 DDG; Hinweis zur Verbraucherschlichtung nach § 36 VSBG.
// Kein Link zur EU-OS-Plattform: Sie wurde zum 20.07.2025 eingestellt (VO (EU) 2024/3228).
export default function Page() {
  return (
    <article className="legal" style={{ maxWidth: 760 }}>
      <h1>Impressum</h1>
      <LegalDraft />
      <h2>Anbieter</h2>
      <p><Ph>Firma und Rechtsform</Ph><br /><Ph>Straße Hausnummer</Ph><br /><Ph>PLZ Ort</Ph></p>
      <p>Vertreten durch: <Ph>Geschäftsführung / Inhaber</Ph></p>
      <h2>Kontakt</h2>
      <p>Telefon: <Ph>Telefonnummer</Ph><br />E-Mail: <Ph>E-Mail-Adresse</Ph></p>
      <h2>Register und Steuer</h2>
      <p>Registergericht: <Ph>Amtsgericht</Ph>, Registernummer: <Ph>HRB …</Ph><br />Umsatzsteuer-ID nach § 27a UStG: <Ph>DE…</Ph></p>
      <h2>Tätigkeit</h2>
      <p>Wir vermitteln Strom- und Gaslieferverträge im Namen und auf Rechnung der jeweils genannten Energielieferanten (Pilot-Distribution: POWERCOWNT). Vertragspartner für die Energielieferung ist ausschließlich der im Angebot genannte Lieferant. Wir erhalten für die Vermittlung eine Provision vom Lieferanten bzw. von der Distribution.</p>
      <p>Gewerbeerlaubnis/zuständige Behörde: <Ph>falls erforderlich, z. B. Gewerbeamt …</Ph></p>
      <h2>Verbraucherstreitbeilegung</h2>
      <p><Ph>Variante wählen:</Ph> Wir sind nicht bereit und nicht verpflichtet, an Streitbeilegungsverfahren vor einer Verbraucherschlichtungsstelle teilzunehmen (§ 36 VSBG). Für Streitigkeiten aus dem Energieliefervertrag ist die Schlichtungsstelle Energie e. V. zuständig (§ 111b EnWG); Angaben dazu finden Sie in den Vertragsunterlagen des Lieferanten.</p>
      <h2>Verantwortlich für den Inhalt</h2>
      <p><Ph>Name, Anschrift</Ph></p>
    </article>
  );
}
