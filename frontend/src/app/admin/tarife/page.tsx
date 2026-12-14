"use client";
import { useEffect, useState } from "react";
import { api, date, type AdminTariff, type Distribution } from "@/lib/api";
import { ErrorBox, Field, Select } from "@/components/ui";

type Form = Record<string, string | boolean>;
const TEXT_FIELDS: [string, string][] = [
  ["tarifname", "Tarifname"], ["lieferantName", "Lieferant: Name"], ["lieferantAnschrift", "Lieferant: Anschrift"],
  ["lieferantRegistergericht", "Registergericht"], ["lieferantRegisterNr", "Registernummer"], ["lieferantKontakt", "Kontakt (Telefon, E-Mail)"],
  ["arbeitspreisCtKwh", "Arbeitspreis brutto (ct/kWh)"], ["grundpreisEurMonat", "Grundpreis brutto (€/Monat)"],
  ["laufzeitMonate", "Laufzeit (Monate)"], ["verlaengerung", "Verlängerung"], ["kuendigungsfrist", "Kündigungsfrist"],
  ["preisgarantie", "Preisgarantie"], ["preisanpassung", "Preisanpassung"], ["bonus", "Bonus (optional)"],
  ["zahlungsweisen", "Zahlungsweisen (kommagetrennt)"], ["haftung", "Haftung"], ["schlichtungsstelle", "Schlichtungsstelle / BNetzA"],
  ["wechselHinweis", "Hinweis Lieferantenwechsel"], ["plzPraefixe", "PLZ-Präfixe (leer = bundesweit)"], ["agbVersion", "AGB-Version"],
  ["gueltigAb", "Gültig ab"], ["gueltigBis", "Gültig bis (optional)"],
];
const EMPTY: Form = { kundengruppe: "PRIVAT", sparte: "STROM", zahlungsweisen: "LASTSCHRIFT,UEBERWEISUNG", neueinzugErlaubt: false };

export default function TarifPflege() {
  const [list, setList] = useState<AdminTariff[]>([]);
  const [dists, setDists] = useState<Distribution[]>([]);
  const [form, setForm] = useState<Form | null>(null);
  const [editId, setEditId] = useState<string | null>(null);
  const [error, setError] = useState<unknown>(null);

  const load = () => api<AdminTariff[]>("/admin/tariffs").then(setList).catch(setError);
  useEffect(() => { void load(); api<Distribution[]>("/admin/distributions").then(setDists).catch(setError); }, []);

  async function act(fn: () => Promise<unknown>) {
    setError(null);
    try { await fn(); await load(); } catch (e) { setError(e); }
  }

  function edit(t: AdminTariff["tariff"]) {
    const f: Form = {};
    for (const [k, v] of Object.entries(t)) if (v != null) f[k] = typeof v === "boolean" ? v : String(v);
    setForm(f); setEditId(t.id); window.scrollTo({ top: 0 });
  }

  async function save(e: React.FormEvent) {
    e.preventDefault();
    const body: Record<string, unknown> = { ...form };
    for (const k of Object.keys(body)) if (body[k] === "") body[k] = null;
    await act(async () => {
      if (editId) await api(`/admin/tariffs/${editId}`, { method: "PUT", json: body });
      else await api("/admin/tariffs", { method: "POST", json: body });
      setForm(null); setEditId(null);
    });
  }

  return (
    <>
      <h1>Tarifpflege</h1>
      <p className="lead">Tarife aus Preisblättern erfassen. Freigabe im Vier-Augen-Prinzip; buchbar ist nur ein Tarif mit allen Pflichtangaben nach § 41 Abs. 1 EnWG.</p>
      <ErrorBox error={error} />
      {!form && <button className="btn" onClick={() => { setForm({ ...EMPTY, distributionId: dists[0]?.id ?? "" }); setEditId(null); }}>Neuer Tarif</button>}
      {form && (
        <form className="card stack" onSubmit={save}>
          <h2 style={{ marginTop: 0 }}>{editId ? "Entwurf bearbeiten" : "Neuer Tarif (Entwurf)"}</h2>
          <div className="grid-3">
            <Select label="Distribution" required value={form.distributionId as string} onChange={(v) => setForm({ ...form, distributionId: v })} options={dists.map((d) => [d.id, d.name])} />
            <Select label="Sparte" required value={form.sparte as string} onChange={(v) => setForm({ ...form, sparte: v })} options={[["STROM", "Strom"], ["GAS", "Gas"]]} />
            <Select label="Kundengruppe" required value={form.kundengruppe as string} onChange={(v) => setForm({ ...form, kundengruppe: v })} options={[["PRIVAT", "Privat"], ["GEWERBE", "Gewerbe"]]} />
          </div>
          <div className="grid-2">
            {TEXT_FIELDS.map(([k, l]) => (
              <Field key={k} label={l} type={k.startsWith("gueltig") ? "date" : "text"} value={(form[k] as string) ?? ""}
                onChange={(e) => setForm({ ...form, [k]: e.target.value })} />
            ))}
          </div>
          <label className="check"><input type="checkbox" checked={!!form.neueinzugErlaubt} onChange={(e) => setForm({ ...form, neueinzugErlaubt: e.target.checked })} /><span>Neueinzug erlaubt</span></label>
          <div className="row"><button className="btn">Entwurf speichern</button><button type="button" className="btn plain" onClick={() => setForm(null)}>Abbrechen</button></div>
        </form>
      )}
      <div className="card" style={{ padding: 0, overflowX: "auto", marginTop: 24 }}>
        <table>
          <thead><tr><th>Tarif</th><th>Version</th><th>Status</th><th>Gültig ab</th><th>Pflichtangaben</th><th></th></tr></thead>
          <tbody>
            {list.map(({ tariff: t, fehlendePflichtangaben: m }) => (
              <tr key={t.id}>
                <td>{t.tarifname ?? "(ohne Namen)"}<br /><span className="small muted">{t.sparte} · {String(t.kundengruppe)}</span></td>
                <td>{t.version}</td>
                <td><span className={`badge ${t.status === "FREIGEGEBEN" ? "ok" : t.status === "ENTWURF" ? "warn" : ""}`}>{t.status}</span></td>
                <td>{date(t.gueltigAb as string)}</td>
                <td>{m.length === 0 ? <span className="badge ok">vollständig</span> : <details><summary className="small">{m.length} fehlen</summary><ul className="small">{m.map((x) => <li key={x}>{x}</li>)}</ul></details>}</td>
                <td className="row">
                  {t.status === "ENTWURF" && <>
                    <button className="btn small secondary" onClick={() => edit(t)}>Bearbeiten</button>
                    <button className="btn small" disabled={m.length > 0} onClick={() => act(() => api(`/admin/tariffs/${t.id}/release`, { method: "POST" }))}>Freigeben</button>
                  </>}
                  {t.status === "FREIGEGEBEN" && <button className="btn small secondary" onClick={() => act(() => api(`/admin/tariffs/${t.id}/new-version`, { method: "POST" }))}>Neue Version</button>}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}
