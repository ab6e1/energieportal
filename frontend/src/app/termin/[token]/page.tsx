"use client";
import { use, useEffect, useState } from "react";
import { api, dateTime, type Join, type PublicMeeting } from "@/lib/api";
import { ErrorBox } from "@/components/ui";

/** Beitritt für externe Gäste per persönlichem Link (ohne Konto). */
export default function TerminPage({ params }: { params: Promise<{ token: string }> }) {
  const { token } = use(params);
  const [m, setM] = useState<PublicMeeting | null>(null);
  const [error, setError] = useState<unknown>(null);
  useEffect(() => { api<PublicMeeting>(`/public/termin/${token}`).then(setM).catch(setError); }, [token]);
  async function join() {
    setError(null);
    try { const j = await api<Join>(`/public/termin/${token}/join`, { method: "POST" }); window.location.assign(j.url); }
    catch (e) { setError(e); }
  }
  return (
    <div style={{ maxWidth: 620 }}>
      <h1>Videotermin</h1>
      <ErrorBox error={error} />
      {m && (
        <div className="card stack">
          <h3 style={{ margin: 0 }}>{m.titel}</h3>
          <p>Guten Tag {m.name}, Ihr Termin beginnt am {dateTime(m.beginn)} und endet um {new Date(m.ende).toLocaleTimeString("de-DE", { hour: "2-digit", minute: "2-digit" })} Uhr.</p>
          {m.beschreibung && <p className="muted" style={{ whiteSpace: "pre-wrap" }}>{m.beschreibung}</p>}
          {m.status === "ABGESAGT"
            ? <span className="badge err">Der Termin wurde abgesagt.</span>
            : <button className="btn" onClick={join}>Jetzt beitreten</button>}
          <p className="small muted">Sie benötigen nur einen aktuellen Browser mit Kamera und Mikrofon. Die Besprechung läuft über unseren eigenen Videoserver und wird nicht aufgezeichnet.</p>
        </div>
      )}
    </div>
  );
}
