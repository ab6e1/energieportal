"use client";
import Link from "next/link";
import { useState } from "react";
import { api, ct, eur, type Sparte, type TariffView } from "@/lib/api";
import { ErrorBox, Field, Segmented } from "./ui";

const PRESETS: Record<Sparte, [string, number][]> = {
  STROM: [["1 Person", 1500], ["2 Personen", 2500], ["3 Personen", 3500], ["4 Personen", 4250]],
  GAS: [["Wohnung", 8000], ["Reihenhaus", 15000], ["Einfamilienhaus", 20000]],
};

export function TariffFinder() {
  const [sparte, setSparte] = useState<Sparte>("STROM");
  const [plz, setPlz] = useState("");
  const [kwh, setKwh] = useState(2500);
  const [result, setResult] = useState<TariffView[] | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);

  async function search(e: React.FormEvent) {
    e.preventDefault();
    setBusy(true); setError(null);
    try {
      setResult(await api<TariffView[]>(`/tariffs?plz=${encodeURIComponent(plz)}&sparte=${sparte}&verbrauchKwh=${kwh}`));
    } catch (err) { setError(err); setResult(null); } finally { setBusy(false); }
  }

  return (
    <div className="stack">
      <form className="card stack" onSubmit={search} aria-label="Tarifrechner">
        <Segmented label="Sparte" value={sparte} onChange={(s) => { setSparte(s); setKwh(PRESETS[s][1]?.[1] ?? PRESETS[s][0][1]); }}
          options={[["STROM", "Strom"], ["GAS", "Gas"]]} />
        <div className="grid-3">
          <Field label="Postleitzahl" inputMode="numeric" pattern="\d{5}" maxLength={5} required value={plz}
            onChange={(e) => setPlz(e.target.value.replace(/\D/g, ""))} autoComplete="postal-code" />
          <Field label="Jahresverbrauch (kWh)" type="number" min={1} required value={kwh}
            onChange={(e) => setKwh(Number(e.target.value))} hint="Steht auf Ihrer letzten Jahresabrechnung." />
          <div className="field" style={{ alignSelf: "end" }}>
            <button className="btn" disabled={busy || plz.length !== 5}>{busy ? "Suche …" : "Tarife anzeigen"}</button>
          </div>
        </div>
        <div className="row small">
          <span className="muted">Schätzwerte:</span>
          {PRESETS[sparte].map(([l, v]) => (
            <button key={l} type="button" className="btn small secondary" onClick={() => setKwh(v)}>{l} · {v.toLocaleString("de-DE")} kWh</button>
          ))}
        </div>
      </form>

      <ErrorBox error={error} />
      {result && (
        <section aria-live="polite" className="stack">
          <h2>{result.length} {result.length === 1 ? "Tarif" : "Tarife"} für {plz}</h2>
          {result.length === 0 && <p className="muted">Für diese Postleitzahl sind derzeit keine Tarife verfügbar.</p>}
          {result.map((t) => (
            <article key={t.id} className="card tariff">
              <div>
                <h3>{t.tarifname}</h3>
                <div className="muted small">{t.lieferantName} · vermittelt über {t.distributionName}</div>
                <div className="row small" style={{ marginTop: 10 }}>
                  <span className="badge">{t.laufzeitMonate} Monate Laufzeit</span>
                  <span className="badge">{ct(t.arbeitspreisCtKwh)}</span>
                  <span className="badge">Grundpreis {eur(t.grundpreisEurMonat)}/Monat</span>
                  {!t.neueinzugErlaubt && <span className="badge warn">Nicht für Neueinzug</span>}
                </div>
              </div>
              <div style={{ textAlign: "right" }}>
                <div className="price-big">{eur(t.preis?.abschlagEurMonat)}</div>
                <div className="muted small">pro Monat (voraussichtl.) · {eur(t.preis?.jahreskostenEur)}/Jahr</div>
                <div className="row" style={{ justifyContent: "flex-end", marginTop: 10 }}>
                  <Link className="btn secondary small" href={`/tarife/${t.id}?kwh=${kwh}`}>Details</Link>
                  <Link className="btn small" href={`/bestellen?tarif=${t.id}&kwh=${kwh}&plz=${plz}`}>Auswählen</Link>
                </div>
              </div>
            </article>
          ))}
          <p className="muted small">Alle Preise brutto inkl. Steuern und Abgaben. Der Abschlag wird verbindlich vom Lieferanten festgelegt.</p>
        </section>
      )}
    </div>
  );
}
