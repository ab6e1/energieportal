"use client";
import { dateTime, type Receipt } from "@/lib/api";

/** Eingangsbestätigung auf dem Bildschirm; speicher- und druckbar (§ 312k Abs. 4 BGB). */
export function ReceiptView({ r, title }: { r: Receipt; title: string }) {
  return (
    <div className="stack">
      <div className="alert info" role="status" aria-live="polite">
        <strong>{title}</strong><br />
        Eingegangen am {dateTime(r.eingangAm)} Uhr. Eine Bestätigung haben wir an Ihre E-Mail-Adresse gesendet.
      </div>
      <div className="card">
        <h3>Inhalt Ihrer Erklärung</h3>
        <pre style={{ whiteSpace: "pre-wrap", fontFamily: "inherit", margin: 0 }}>{r.inhalt}</pre>
        <p className="small muted">Eingang: {dateTime(r.eingangAm)} · Referenz: {r.id}</p>
      </div>
      <div className="row">
        <button className="btn secondary" onClick={() => window.print()}>Bestätigung drucken oder als PDF speichern</button>
      </div>
    </div>
  );
}
