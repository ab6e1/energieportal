"use client";
import { useCallback, useEffect, useState } from "react";
import { api, date, eur, type CommissionRule, type Distribution } from "@/lib/api";
import { ErrorBox, Field, Select } from "@/components/ui";

export default function ProvisionsRegeln() {
  const [rules, setRules] = useState<CommissionRule[]>([]);
  const [dists, setDists] = useState<Distribution[]>([]);
  const [f, setF] = useState({ distributionId: "", sparte: "STROM", kundengruppe: "PRIVAT", fixEur: "", proMwhEur: "", gueltigAb: new Date().toISOString().slice(0, 10) });
  const [error, setError] = useState<unknown>(null);
  const load = useCallback(() => api<CommissionRule[]>("/admin/commission-rules").then(setRules).catch(setError), []);
  useEffect(() => { void load(); api<Distribution[]>("/admin/distributions").then(setDists).catch(setError); }, [load]);
  const n = (v: string) => Number(v.replace(",", ".") || "0");
  const distName = (id: string) => dists.find((d) => d.id === id)?.name ?? id;

  async function submit(e: React.FormEvent) {
    e.preventDefault(); setError(null);
    try { await api("/admin/commission-rules", { method: "POST", json: { ...f, fixEur: n(f.fixEur), proMwhEur: n(f.proMwhEur) } }); await load(); }
    catch (err) { setError(err); }
  }

  return (
    <>
      <h1>Provisionsregeln</h1>
      <p className="lead">Sätze aus dem Vertriebspartnervertrag je Distribution. Es gilt die jüngste Regel, deren Beginn am Annahmetag erreicht ist; Änderungen wirken nicht rückwirkend.</p>
      <ErrorBox error={error} />
      <div className="card" style={{ padding: 0, overflowX: "auto" }}>
        <table>
          <thead><tr><th>Distribution</th><th>Sparte</th><th>Kundengruppe</th><th>Fix</th><th>je MWh</th><th>Gültig ab</th></tr></thead>
          <tbody>
            {rules.length === 0 && <tr><td colSpan={6} className="muted">Keine Regeln.</td></tr>}
            {rules.map((r) => <tr key={r.id}><td>{distName(r.distributionId)}</td><td>{r.sparte === "STROM" ? "Strom" : "Gas"}</td><td>{r.kundengruppe === "PRIVAT" ? "Privat" : "Gewerbe"}</td><td>{eur(r.fixEur)}</td><td>{eur(r.proMwhEur)}</td><td>{date(r.gueltigAb)}</td></tr>)}
          </tbody>
        </table>
      </div>
      <form className="card stack" style={{ marginTop: 16 }} onSubmit={submit}>
        <h3>Neue Regel</h3>
        <div className="grid-3">
          <Select label="Distribution" required value={f.distributionId} onChange={(v) => setF({ ...f, distributionId: v })} options={dists.map((d) => [d.id, d.name])} />
          <Select label="Sparte" required value={f.sparte} onChange={(v) => setF({ ...f, sparte: v })} options={[["STROM", "Strom"], ["GAS", "Gas"]]} />
          <Select label="Kundengruppe" required value={f.kundengruppe} onChange={(v) => setF({ ...f, kundengruppe: v })} options={[["PRIVAT", "Privat"], ["GEWERBE", "Gewerbe"]]} />
          <Field label="Fixbetrag €" inputMode="decimal" value={f.fixEur} onChange={(e) => setF({ ...f, fixEur: e.target.value })} />
          <Field label="€ je MWh Jahresverbrauch" inputMode="decimal" value={f.proMwhEur} onChange={(e) => setF({ ...f, proMwhEur: e.target.value })} />
          <Field label="Gültig ab" type="date" required value={f.gueltigAb} onChange={(e) => setF({ ...f, gueltigAb: e.target.value })} />
        </div>
        <button className="btn">Regel speichern</button>
      </form>
    </>
  );
}
