/** Kennzeichnung für Rechtstexte, die vor dem Livegang von der Rechtsberatung finalisiert werden müssen. */
export function LegalDraft() {
  return <div className="alert warn" role="note"><strong>Vorlage für die Pilotphase.</strong> Gelb markierte Platzhalter sind vor dem Livegang zu ergänzen; der Text ist anwaltlich zu prüfen.</div>;
}
export const Ph = ({ children }: { children: React.ReactNode }) => <span className="ph">[{children}]</span>;
