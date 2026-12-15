"use client";
import { useState } from "react";
import { api, type Meeting } from "@/lib/api";
import { ErrorBox, Field, Segmented } from "@/components/ui";

function localInput(d: Date) {
  const p = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`;
}

/** Termin anlegen; Zeiten werden in der lokalen Zeitzone des Browsers eingegeben und als UTC übertragen. */
export function MeetingForm({ anfrageId, defaultGuest, onCreated }: {
  anfrageId?: string; defaultGuest?: { name: string; email: string }; onCreated: (m: Meeting) => void;
}) {
  const start = new Date(Date.now() + 24 * 3600e3); start.setMinutes(0, 0, 0); start.setHours(10);
  const [typ, setTyp] = useState<"KUNDENTERMIN" | "TEAMMEETING">("KUNDENTERMIN");
  const [titel, setTitel] = useState(anfrageId ? "Beratung Strom/Gas" : "");
  const [beginn, setBeginn] = useState(localInput(start));
  const [dauer, setDauer] = useState("45");
  const [gaeste, setGaeste] = useState(defaultGuest ? `${defaultGuest.name} <${defaultGuest.email}>` : "");
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);

  function parseGuests() {
    return gaeste.split(/[\n,;]+/).map((s) => s.trim()).filter(Boolean).map((s) => {
      const m = s.match(/^(.*)<([^>]+)>$/);
      return m ? { name: m[1].trim() || m[2].trim(), email: m[2].trim() } : { name: s.split("@")[0], email: s };
    });
  }

  async function submit(e: React.FormEvent) {
    e.preventDefault(); setBusy(true); setError(null);
    try {
      const b = new Date(beginn);
      const m = await api<Meeting>("/meetings", { method: "POST", json: {
        titel, typ, beginn: b.toISOString(), ende: new Date(b.getTime() + Number(dauer) * 60e3).toISOString(),
        teilnehmer: parseGuests(), anfrageId: anfrageId ?? null,
      } });
      onCreated(m);
    } catch (err) { setError(err); } finally { setBusy(false); }
  }

  return (
    <form className="stack" onSubmit={submit}>
      <ErrorBox error={error} />
      {!anfrageId && <Segmented label="Art des Termins" value={typ} onChange={setTyp} options={[["KUNDENTERMIN", "Kundentermin"], ["TEAMMEETING", "Teammeeting"]]} />}
      <Field label="Thema" required maxLength={200} value={titel} onChange={(e) => setTitel(e.target.value)} />
      <div className="grid-2">
        <Field label="Beginn" type="datetime-local" required value={beginn} onChange={(e) => setBeginn(e.target.value)} />
        <Field label="Dauer (Minuten)" type="number" min={15} max={480} step={15} required value={dauer} onChange={(e) => setDauer(e.target.value)} />
      </div>
      <label className="field"><span>Teilnehmer *</span>
        <textarea rows={3} required value={gaeste} onChange={(e) => setGaeste(e.target.value)} placeholder="Name <mail@beispiel.de>, je Zeile einer" />
        <span className="hint">Externe Gäste erhalten einen persönlichen Link, Mitarbeitende sehen den Termin unter „Termine“.</span></label>
      <button className="btn" disabled={busy}>{busy ? "Wird angelegt …" : "Termin anlegen und einladen"}</button>
    </form>
  );
}
