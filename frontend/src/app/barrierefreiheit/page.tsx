import type { Metadata } from "next";
import { LegalDraft, Ph } from "@/components/LegalDraft";

export const metadata: Metadata = { title: "Barrierefreiheit – Energieportal" };

// Informationen zur Barrierefreiheit der Dienstleistung nach § 14 und Anlage 3 BFSG.
export default function Page() {
  return (
    <article className="legal" style={{ maxWidth: 760 }}>
      <h1>Barrierefreiheit</h1>
      <LegalDraft />
      <h2>Dienstleistung</h2>
      <p>Online-Vergleich und Abschluss von Strom- und Gaslieferverträgen (Dienstleistung im elektronischen Geschäftsverkehr nach § 1 Abs. 3 Nr. 5 BFSG), Kundenkonto, Widerrufs- und Kündigungsfunktion.</p>
      <h2>Wie wir die Anforderungen erfüllen</h2>
      <ul>
        <li>Orientierung an WCAG 2.1 Level AA bzw. EN 301 549.</li>
        <li>Alle Funktionen sind per Tastatur bedienbar; sichtbarer Fokus und „Zum Inhalt springen“-Link.</li>
        <li>Formularfelder haben sichtbare Beschriftungen; Fehlermeldungen werden Screenreadern angesagt.</li>
        <li>Kontraste und Schriftgrößen sind auf gute Lesbarkeit ausgelegt; Hell- und Dunkelmodus werden unterstützt.</li>
        <li>Vertragsbestätigungen werden als PDF und zusätzlich als Text per E-Mail bereitgestellt.</li>
        <li>Alternativ ist ein Abschluss mit persönlicher Unterstützung möglich (Telefon, Termin, Papierformular).</li>
      </ul>
      <h2>Bekannte Einschränkungen</h2>
      <p><Ph>Ergebnis der Prüfung eintragen, z. B. PDF-Dokumente noch nicht vollständig getaggt (PDF/UA).</Ph></p>
      <h2>Kontakt und Feedback</h2>
      <p>Barrieren melden: <Ph>E-Mail / Telefon</Ph>. Wir antworten in der Regel innerhalb von <Ph>Frist</Ph>.</p>
      <h2>Marktüberwachung</h2>
      <p>Zuständige Behörde: <Ph>Marktüberwachungsstelle der Länder für die Barrierefreiheit von Produkten und Dienstleistungen (MLBF), Anschrift</Ph>.</p>
      <p className="small muted">Stand: <Ph>Datum</Ph></p>
    </article>
  );
}
