"use client";
import { use, useEffect, useState } from "react";
import { api, statusLabel, type CopyHelp, type HandoverRow, type OrderView } from "@/lib/api";
import { CopyButton, ErrorBox, Field } from "@/components/ui";

export default function HandoverPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params);
  const [help, setHelp] = useState<CopyHelp | null>(null);
  const [order, setOrder] = useState<OrderView | null>(null);
  const [nr, setNr] = useState("");
  const [error, setError] = useState<unknown>(null);

  async function load() {
    try {
      setHelp(await api<CopyHelp>(`/backoffice/handovers/${id}/copy-help`));
      const rows = await api<HandoverRow[]>("/backoffice/handovers");
      setOrder(rows.find((r) => r.uebergabe.id === id)?.auftrag ?? null);
    } catch (e) { setError(e); }
  }
  useEffect(() => { void load(); }, [id]); // eslint-disable-line react-hooks/exhaustive-deps

  async function act(fn: () => Promise<unknown>) {
    setError(null);
    try { await fn(); await load(); } catch (e) { setError(e); }
  }

  if (!help) return error ? <ErrorBox error={error} /> : <p className="muted">Lädt …</p>;
  const done = help.uebergabe.status === "ERLEDIGT";
  return (
    <>
      <h1>Übergabe an {help.distribution}</h1>
      <p className="lead">{help.tarifname} · Auftrag {statusLabel[order?.status ?? "EINGEREICHT"]}</p>
      <div className="alert info small">Felder in der Reihenfolge des Partnerportal-Formulars. Das Öffnen dieser Seite wird protokolliert.</div>
      <ErrorBox error={error} />
      {help.abschnitte.map((s) => (
        <section key={s.titel}>
          <div className="group-title">{s.titel}</div>
          <div className="group">
            {s.felder.map((f) => (
              <div key={f.label} className="item" style={{ alignItems: "center" }}>
                <span>{f.label}</span>
                <span className="copy"><code>{f.wert || "–"}</code>{f.wert && <CopyButton value={f.wert} />}</span>
              </div>
            ))}
          </div>
        </section>
      ))}

      <div className="card stack" style={{ marginTop: 28 }}>
        {!done ? (<>
          <h3>Übertragung abschließen</h3>
          <Field label="Auftragsnummer im Partnerportal" required value={nr} onChange={(e) => setNr(e.target.value)} />
          <div className="row">
            <button className="btn secondary" onClick={() => act(() => api(`/backoffice/handovers/${id}/claim`, { method: "POST" }))}>Übernehmen</button>
            <button className="btn" disabled={!nr.trim()} onClick={() => act(() => api(`/backoffice/handovers/${id}/complete`, { method: "POST", json: { portalAuftragsnummer: nr } }))}>Als übertragen markieren</button>
          </div>
        </>) : (<>
          <h3>Rückmeldung der Distribution</h3>
          <p className="muted small">Portal-Auftragsnummer: {help.uebergabe.portalAuftragsnummer}</p>
          {order?.status === "UEBERGEBEN" ? (
            <div className="row">
              <button className="btn" onClick={() => act(() => api(`/backoffice/orders/${order.id}/decision`, { method: "POST", json: { status: "ANGENOMMEN" } }))}>Angenommen</button>
              <button className="btn danger" onClick={() => act(() => api(`/backoffice/orders/${order.id}/decision`, { method: "POST", json: { status: "ABGELEHNT" } }))}>Abgelehnt</button>
            </div>
          ) : <p>Status: <strong>{statusLabel[order?.status ?? "EINGEREICHT"]}</strong></p>}
        </>)}
      </div>
    </>
  );
}
