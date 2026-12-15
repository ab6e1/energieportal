"use client";
import { useEffect, useState } from "react";
import { api, date, dateTime, type Declaration } from "@/lib/api";
import { ErrorBox } from "@/components/ui";

type Row = { erklaerung: Declaration; bestaetigenBis: string | null };
const typLabel = { WIDERRUF: "Widerruf", KUENDIGUNG: "Kündigung", LOESCHUNG: "Löschantrag" } as const;

export default function Erklaerungen() {
  const [rows, setRows] = useState<Row[] | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [input, setInput] = useState<Record<string, { kennung?: string; bemerkung?: string; wirksamZum?: string }>>({});
  const load = () => api<Row[]>("/backoffice/declarations").then(setRows).catch(setError);
  useEffect(() => { void load(); }, []);

  async function act(fn: () => Promise<unknown>) {
    setError(null);
    try { await fn(); await load(); } catch (e) { setError(e); }
  }
  const val = (id: string) => input[id] ?? {};
  const upd = (id: string, k: string, v: string) => setInput({ ...input, [id]: { ...val(id), [k]: v } });

  return (
    <>
      <h1>Erklärungen</h1>
      <p className="lead">Widerrufe, Kündigungen und Löschanträge. Kündigungen muss der Lieferant binnen einer Woche in Textform bestätigen (§ 41b Abs. 1 EnWG).</p>
      <ErrorBox error={error} />
      {rows && rows.length === 0 && <div className="card muted">Keine Erklärungen.</div>}
      <div className="stack">
        {rows?.map(({ erklaerung: d, bestaetigenBis }) => {
          const overdue = bestaetigenBis && d.status !== "ERLEDIGT" && new Date(bestaetigenBis) < new Date();
          return (
            <article key={d.id} className="card stack">
              <div className="row" style={{ justifyContent: "space-between" }}>
                <h3 style={{ margin: 0 }}>{typLabel[d.typ]} · {d.name}</h3>
                <span className={`badge ${d.status === "ERLEDIGT" ? "ok" : overdue ? "err" : "warn"}`}>{d.status.toLowerCase()}{overdue ? " · Frist überschritten" : ""}</span>
              </div>
              <div className="group">
                <div className="item"><span>Eingang</span><span>{dateTime(d.eingangAm)}</span></div>
                {d.vertragskennung && <div className="item"><span>Vertragskennung</span><span><code>{d.vertragskennung}</code></span></div>}
                <div className="item"><span>E-Mail</span><span>{d.email}</span></div>
                {d.anschrift && <div className="item"><span>Anschrift</span><span>{d.anschrift}</span></div>}
                {d.kuendigungsart && <div className="item"><span>Art</span><span>{d.kuendigungsart === "ORDENTLICH" ? "ordentlich" : "außerordentlich"}{d.grund ? ` · ${d.grund}` : ""}</span></div>}
                {d.typ === "KUENDIGUNG" && <div className="item"><span>Beendigung zum</span><span>{d.kuendigungZum ? date(d.kuendigungZum) : "nächstmöglich"}</span></div>}
                {d.typ === "KUENDIGUNG" && <div className="item"><span>Bestätigen bis</span><span>{dateTime(bestaetigenBis)}</span></div>}
                {d.typ !== "LOESCHUNG" && <div className="item"><span>Zuordnung</span><span>{d.auftragId ? "zugeordnet" : "nicht zugeordnet"}{d.fristgerecht === true ? " · fristgerecht" : d.fristgerecht === false ? " · nach Fristende" : ""}</span></div>}
                {d.bemerkung && <div className="item"><span>Bemerkungen</span><span style={{ whiteSpace: "pre-wrap" }}>{d.bemerkung}</span></div>}
              </div>
              {d.status !== "ERLEDIGT" && (
                <div className="stack">
                  {d.typ !== "LOESCHUNG" && !d.auftragId && (
                    <div className="row">
                      <input style={{ maxWidth: 220 }} placeholder="Vertragskennung" aria-label="Vertragskennung zuordnen" value={val(d.id).kennung ?? ""} onChange={(e) => upd(d.id, "kennung", e.target.value)} />
                      <button className="btn small secondary" onClick={() => act(() => api(`/backoffice/declarations/${d.id}/assign`, { method: "POST", json: { vertragskennung: val(d.id).kennung } }))}>Zuordnen</button>
                    </div>
                  )}
                  <input placeholder="Bemerkung (z. B. an Distribution gemeldet am …)" aria-label="Bemerkung" value={val(d.id).bemerkung ?? ""} onChange={(e) => upd(d.id, "bemerkung", e.target.value)} />
                  {d.typ === "KUENDIGUNG" && (
                    <label className="field" style={{ maxWidth: 280 }}><span>Vom Lieferanten bestätigtes Vertragsende</span>
                      <input type="date" value={val(d.id).wirksamZum ?? ""} onChange={(e) => upd(d.id, "wirksamZum", e.target.value)} /></label>
                  )}
                  <div className="row">
                    {d.status === "EINGEGANGEN" && <button className="btn small secondary" onClick={() => act(() => api(`/backoffice/declarations/${d.id}/forwarded`, { method: "POST", json: { bemerkung: val(d.id).bemerkung } }))}>An Distribution weitergeleitet</button>}
                    <button className="btn small" onClick={() => act(() => api(`/backoffice/declarations/${d.id}/done`, { method: "POST", json: { bemerkung: val(d.id).bemerkung, wirksamZum: val(d.id).wirksamZum || null } }))}>Erledigt und Kunde informieren</button>
                  </div>
                </div>
              )}
            </article>
          );
        })}
      </div>
    </>
  );
}
