"use client";
import { useCallback, useEffect, useState } from "react";
import { api, date, eur, kwh, type CommissionOverview } from "@/lib/api";
import { useSession } from "@/lib/session";
import { ErrorBox, Field } from "@/components/ui";

const statusBadge = { ERWARTET: "warn", ABGERECHNET: "ok", STORNIERT: "err" } as const;

export default function Provisionen() {
  const { user } = useSession();
  const isAdmin = !!user?.roles.includes("ADMIN");
  const [von, setVon] = useState(`${new Date().getFullYear()}-01-01`);
  const [bis, setBis] = useState(new Date().toISOString().slice(0, 10));
  const [o, setO] = useState<CommissionOverview | null>(null);
  const [sel, setSel] = useState<string[]>([]);
  const [ref, setRef] = useState("");
  const [error, setError] = useState<unknown>(null);
  const load = useCallback(() => api<CommissionOverview>(`/commissions?von=${von}&bis=${bis}`).then((x) => { setO(x); setSel([]); }).catch(setError), [von, bis]);
  useEffect(() => { void load(); }, [load]);

  async function settle() {
    setError(null);
    try { await api("/admin/commissions/settle", { method: "POST", json: { ids: sel, referenz: ref } }); setRef(""); await load(); }
    catch (e) { setError(e); }
  }

  return (
    <>
      <h1>Provisionen</h1>
      <p className="lead">{isAdmin ? "Alle Provisionsansprüche gegenüber den Distributionen." : "Ihre vermittelten Verträge und Provisionen."} Ansprüche entstehen mit der Annahme durch den Lieferanten; ein Widerruf storniert sie.</p>
      <ErrorBox error={error} />
      <div className="card row" style={{ alignItems: "end" }}>
        <div style={{ maxWidth: 200 }}><Field label="Von" type="date" value={von} onChange={(e) => setVon(e.target.value)} /></div>
        <div style={{ maxWidth: 200 }}><Field label="Bis" type="date" value={bis} onChange={(e) => setBis(e.target.value)} /></div>
        <a className="btn secondary" href={`/api/commissions/export.csv?von=${von}&bis=${bis}`}>CSV exportieren</a>
      </div>
      {o && (
        <>
          <div className="grid-3" style={{ marginTop: 16 }}>
            <div className="card"><div className="small muted">Erwartet</div><div className="price-big">{eur(o.summe.erwartet)}</div></div>
            <div className="card"><div className="small muted">Abgerechnet</div><div className="price-big">{eur(o.summe.abgerechnet)}</div></div>
            <div className="card"><div className="small muted">Storniert{o.summe.rueckforderungen > 0 ? ` (davon Rückforderung ${eur(o.summe.rueckforderungen)})` : ""}</div><div className="price-big">{eur(o.summe.storniert)}</div></div>
          </div>
          {o.monate.length > 0 && (
            <div className="card" style={{ marginTop: 16 }}>
              <h3>Nach Monat</h3>
              <table><thead><tr><th>Monat</th><th>Verträge</th><th>Betrag</th></tr></thead>
                <tbody>{o.monate.map((m) => <tr key={m.monat}><td>{m.monat}</td><td>{m.anzahl}</td><td>{eur(m.betrag)}</td></tr>)}</tbody></table>
            </div>
          )}
          <div className="card" style={{ marginTop: 16, padding: 0, overflowX: "auto" }}>
            <table>
              <thead><tr>{isAdmin && <th aria-label="Auswahl" />}<th>Datum</th><th>Kennung</th><th>Vermittler</th><th>Sparte</th><th>Verbrauch</th><th>Betrag</th><th>Status</th></tr></thead>
              <tbody>
                {o.positionen.length === 0 && <tr><td colSpan={8} className="muted">Keine Provisionen im Zeitraum.</td></tr>}
                {o.positionen.map(({ provision: c, vermittler, distribution, ohneRegel }) => (
                  <tr key={c.id}>
                    {isAdmin && <td><input type="checkbox" aria-label={`${c.kennung} auswählen`} disabled={c.status !== "ERWARTET"} checked={sel.includes(c.id)}
                      onChange={(e) => setSel(e.target.checked ? [...sel, c.id] : sel.filter((x) => x !== c.id))} /></td>}
                    <td>{date(c.entstandenAm)}</td>
                    <td><code>{c.kennung}</code><div className="small muted">{distribution} · {c.kundengruppe === "GEWERBE" ? "Gewerbe" : "Privat"}</div></td>
                    <td>{vermittler}</td>
                    <td>{c.sparte === "STROM" ? "Strom" : "Gas"}</td>
                    <td>{kwh(c.jahresverbrauchKwh)}</td>
                    <td>{eur(c.betragEur)}{ohneRegel && <div className="small" style={{ color: "var(--warn)" }}>keine Regel hinterlegt</div>}</td>
                    <td><span className={`badge ${statusBadge[c.status]}`}>{c.status.toLowerCase()}{c.rueckforderung ? " · Rückforderung" : ""}</span>{c.abrechnungRef && <div className="small muted">{c.abrechnungRef}</div>}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {isAdmin && sel.length > 0 && (
            <div className="card row" style={{ marginTop: 16, alignItems: "end" }}>
              <div style={{ maxWidth: 280 }}><Field label="Abrechnungsreferenz (Gutschrift-Nr.)" required value={ref} onChange={(e) => setRef(e.target.value)} /></div>
              <button className="btn" disabled={!ref.trim()} onClick={settle}>{sel.length} als abgerechnet markieren</button>
            </div>
          )}
        </>
      )}
    </>
  );
}
