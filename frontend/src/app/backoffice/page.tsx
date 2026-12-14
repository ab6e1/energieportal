"use client";
import Link from "next/link";
import { useEffect, useState } from "react";
import { api, dateTime, statusLabel, type HandoverRow } from "@/lib/api";
import { ErrorBox } from "@/components/ui";

export default function Backoffice() {
  const [rows, setRows] = useState<HandoverRow[] | null>(null);
  const [error, setError] = useState<unknown>(null);
  useEffect(() => { api<HandoverRow[]>("/backoffice/handovers").then(setRows).catch(setError); }, []);
  return (
    <>
      <h1>Übergaben</h1>
      <p className="lead">Eingereichte Aufträge ins Partnerportal der Distribution übertragen und die Portal-Auftragsnummer zurückmelden.</p>
      <ErrorBox error={error} />
      {rows && (
        <div className="card" style={{ padding: 0, overflowX: "auto" }}>
          <table>
            <thead><tr><th>Eingang</th><th>Kunde</th><th>Tarif</th><th>Übergabe</th><th>Auftrag</th><th></th></tr></thead>
            <tbody>
              {rows.length === 0 && <tr><td colSpan={6} className="muted">Keine Übergaben.</td></tr>}
              {rows.map((r) => (
                <tr key={r.uebergabe.id}>
                  <td>{dateTime(r.uebergabe.createdAt)}</td>
                  <td>{r.auftrag.vorname} {r.auftrag.nachname}<br /><span className="small muted">{r.auftrag.plz} {r.auftrag.ort}</span></td>
                  <td>{r.tarifname}</td>
                  <td><span className={`badge ${r.uebergabe.status === "ERLEDIGT" ? "ok" : "warn"}`}>{r.uebergabe.status.replace("_", " ").toLowerCase()}</span>
                    {r.uebergabe.portalAuftragsnummer && <div className="small muted">{r.uebergabe.portalAuftragsnummer}</div>}</td>
                  <td>{statusLabel[r.auftrag.status]}</td>
                  <td><Link className="btn small secondary" href={`/backoffice/${r.uebergabe.id}`}>Öffnen</Link></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
