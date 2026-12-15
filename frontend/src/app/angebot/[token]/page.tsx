"use client";
import { use, useEffect, useState } from "react";
import { api, date, dateTime, eur, kwh, offerStatusLabel, type Offer, type PublicOffer } from "@/lib/api";
import { ErrorBox, Field, Item } from "@/components/ui";

/** Angebotsansicht für Gewerbekunden per persönlichem Link (ohne Konto). */
export default function AngebotPage({ params }: { params: Promise<{ token: string }> }) {
  const { token } = use(params);
  const [p, setP] = useState<PublicOffer | null>(null);
  const [result, setResult] = useState<Offer | null>(null);
  const [name, setName] = useState("");
  const [vb, setVb] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);
  useEffect(() => { api<PublicOffer>(`/public/angebot/${token}`).then(setP).catch(setError); }, [token]);

  async function act(path: string, json?: unknown) {
    setBusy(true); setError(null);
    try { setResult(await api<Offer>(`/public/angebot/${token}/${path}`, { method: "POST", json })); }
    catch (e) { setError(e); } finally { setBusy(false); }
  }

  if (result) return (
    <div style={{ maxWidth: 620 }}>
      <h1>{result.status === "ANGENOMMEN" ? "Angebot angenommen" : "Angebot abgelehnt"}</h1>
      <div className="card stack">
        {result.status === "ANGENOMMEN"
          ? <p>Vielen Dank. Ihre Annahme ist am {dateTime(result.entschiedenAm)} eingegangen. Sie erhalten eine Bestätigung per E-Mail. Wir leiten den Auftrag an {result.lieferant} weiter; der Liefervertrag kommt mit dessen Bestätigung zustande.</p>
          : <p>Schade. Wir haben Ihre Ablehnung gespeichert. Sprechen Sie uns gern an, wenn sich Ihr Bedarf ändert.</p>}
      </div>
    </div>
  );
  if (!p) return <><h1>Angebot</h1><ErrorBox error={error} />{!error && <p className="muted">Wird geladen …</p>}</>;
  const o = p.angebot;
  const offen = o.status === "VERSENDET" && !p.abgelaufen;

  return (
    <div style={{ maxWidth: 720 }}>
      <h1>Ihr Angebot {o.nummer}</h1>
      <p className="lead">Für {p.firma}, z. Hd. {p.ansprechpartner}. Gültig bis {date(o.gueltigBis)}.</p>
      <ErrorBox error={error} />
      <div className="card stack">
        <div className="row" style={{ justifyContent: "space-between" }}>
          <h3 style={{ margin: 0 }}>{o.sparte === "STROM" ? "Strom" : "Erdgas"} · {o.lieferant}</h3>
          <span className={`badge ${offen ? "warn" : o.status === "ANGENOMMEN" ? "ok" : "err"}`}>{p.abgelaufen && o.status === "VERSENDET" ? "abgelaufen" : offerStatusLabel[o.status]}</span>
        </div>
        <div className="price-big">{eur(o.jahreskostenNettoEur)} <span className="small muted">netto pro Jahr (Prognose)</span></div>
        <div className="group">
          <Item k="Arbeitspreis (netto)">{new Intl.NumberFormat("de-DE", { minimumFractionDigits: 2, maximumFractionDigits: 4 }).format(o.arbeitspreisCt)} ct/kWh</Item>
          <Item k="Grundpreis (netto)">{eur(o.grundpreisEurMonat)} pro Monat</Item>
          <Item k="Jahresverbrauch">{kwh(o.jahresverbrauchKwh)}</Item>
          <Item k="Laufzeit">{o.laufzeitMonate} Monate</Item>
          <Item k="Preisgarantie">{o.preisgarantieBis ? `bis ${date(o.preisgarantieBis)} (ohne Steuern, Abgaben, Umlagen)` : "keine"}</Item>
          {o.bemerkung && <Item k="Hinweise">{o.bemerkung}</Item>}
        </div>
        <p className="small muted">Alle Preise zzgl. gesetzlicher Umsatzsteuer. Maßgeblich sind die Allgemeinen Geschäftsbedingungen des Lieferanten.</p>
        <a className="btn secondary" href={`/api/public/angebot/${token}/pdf`}>Angebot als PDF</a>
      </div>
      {offen && (
        <form className="card stack" style={{ marginTop: 16 }} onSubmit={(e) => { e.preventDefault(); void act("annehmen", { name, vertretungsberechtigt: vb }); }}>
          <h3>Angebot annehmen</h3>
          <Field label="Ihr vollständiger Name" required autoComplete="name" value={name} onChange={(e) => setName(e.target.value)} />
          <label className="check"><input type="checkbox" checked={vb} onChange={(e) => setVb(e.target.checked)} />
            <span>Ich bin berechtigt, {p.firma} bei diesem Vertragsschluss zu vertreten.</span></label>
          <div className="row" style={{ justifyContent: "space-between" }}>
            <button type="button" className="btn plain" disabled={busy} onClick={() => act("ablehnen")}>Ablehnen</button>
            <button className="btn" disabled={busy || !vb || !name.trim()}>Angebot verbindlich annehmen</button>
          </div>
        </form>
      )}
    </div>
  );
}
