"use client";
import { useState } from "react";
import Link from "next/link";
import { api, dateTime } from "@/lib/api";
import { ErrorBox, Field } from "@/components/ui";

/** Anfrage für Gewerbekunden: Grundlage für Beratungstermin und individuelles Angebot. */
export default function Gewerbe() {
  const [f, setF] = useState({ firma: "", ansprechpartner: "", email: "", telefon: "", plz: "", ort: "", stromKwh: "", gasKwh: "", abnahmestellen: "1", nachricht: "" });
  const [ds, setDs] = useState(false);
  const [done, setDone] = useState<{ id: string; eingangAm: string } | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);
  const set = (k: keyof typeof f) => (e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => setF({ ...f, [k]: e.target.value });
  const num = (v: string) => (v.trim() === "" ? null : Number(v.replace(/\./g, "")));

  async function submit(e: React.FormEvent) {
    e.preventDefault(); setBusy(true); setError(null);
    try {
      setDone(await api("/public/gewerbe/anfrage", { method: "POST", json: {
        ...f, telefon: f.telefon || null, ort: f.ort || null, nachricht: f.nachricht || null,
        stromKwh: num(f.stromKwh), gasKwh: num(f.gasKwh), abnahmestellen: num(f.abnahmestellen) ?? 1, datenschutzGelesen: ds,
      } }));
    } catch (err) { setError(err); } finally { setBusy(false); }
  }

  if (done) return (
    <div style={{ maxWidth: 620 }}>
      <h1>Vielen Dank.</h1>
      <div className="card stack">
        <p>Ihre Anfrage ist am {dateTime(done.eingangAm)} eingegangen. Wir melden uns, um einen Beratungstermin per Video zu vereinbaren, und erstellen Ihnen ein individuelles Angebot.</p>
        <p className="small muted">Referenz: {done.id}</p>
        <Link className="btn secondary" href="/">Zur Startseite</Link>
      </div>
    </div>
  );

  return (
    <div style={{ maxWidth: 720 }}>
      <h1>Gewerbekunden</h1>
      <p className="lead">Für Unternehmen kalkulieren wir Strom und Gas individuell. Nennen Sie uns Ihren Bedarf, wir beraten Sie in einem persönlichen Videotermin.</p>
      <ErrorBox error={error} />
      <form className="card stack" onSubmit={submit}>
        <div className="grid-2">
          <Field label="Firma" required autoComplete="organization" value={f.firma} onChange={set("firma")} />
          <Field label="Ansprechpartner" required autoComplete="name" value={f.ansprechpartner} onChange={set("ansprechpartner")} />
          <Field label="E-Mail" type="email" required autoComplete="email" value={f.email} onChange={set("email")} />
          <Field label="Telefon" type="tel" autoComplete="tel" value={f.telefon} onChange={set("telefon")} />
          <Field label="PLZ" required inputMode="numeric" pattern="\d{5}" maxLength={5} value={f.plz} onChange={set("plz")} />
          <Field label="Ort" value={f.ort} onChange={set("ort")} />
        </div>
        <div className="grid-3">
          <Field label="Strom kWh/Jahr" inputMode="numeric" value={f.stromKwh} onChange={set("stromKwh")} hint="Steht auf der Jahresrechnung." />
          <Field label="Gas kWh/Jahr" inputMode="numeric" value={f.gasKwh} onChange={set("gasKwh")} />
          <Field label="Abnahmestellen" type="number" min={1} value={f.abnahmestellen} onChange={set("abnahmestellen")} />
        </div>
        <label className="field"><span>Nachricht</span>
          <textarea rows={4} maxLength={4000} value={f.nachricht} onChange={set("nachricht")} placeholder="z. B. Lastgang vorhanden, Wunschtermin für die Beratung" /></label>
        <label className="check">
          <input type="checkbox" checked={ds} onChange={(e) => setDs(e.target.checked)} />
          <span>Ich habe die Datenschutzhinweise gelesen. Wir verarbeiten Ihre Angaben nur, um Ihre Anfrage zu beantworten und ein Angebot zu erstellen (Art. 6 Abs. 1 lit. b DSGVO).</span>
        </label>
        <button className="btn" disabled={busy || !ds}>{busy ? "Wird gesendet …" : "Anfrage senden"}</button>
      </form>
    </div>
  );
}
