"use client";
import Link from "next/link";
import { useEffect, useState } from "react";
import { api, dateTime, inquiryStatusLabel, kwh, type Inquiry } from "@/lib/api";
import { ErrorBox } from "@/components/ui";

export default function Vertrieb() {
  const [rows, setRows] = useState<Inquiry[] | null>(null);
  const [error, setError] = useState<unknown>(null);
  useEffect(() => { api<Inquiry[]>("/vertrieb/anfragen").then(setRows).catch(setError); }, []);
  return (
    <>
      <h1>Gewerbe-Anfragen</h1>
      <p className="lead">Anfragen übernehmen, Beratungstermin planen und ein individuelles Angebot erstellen.</p>
      <ErrorBox error={error} />
      {rows && rows.length === 0 && <div className="card muted">Keine Anfragen.</div>}
      {rows && rows.length > 0 && (
        <div className="card" style={{ padding: 0, overflowX: "auto" }}>
          <table>
            <thead><tr><th>Eingang</th><th>Firma</th><th>Bedarf</th><th>PLZ</th><th>Status</th></tr></thead>
            <tbody>
              {rows.map((a) => (
                <tr key={a.id}>
                  <td>{dateTime(a.eingangAm)}</td>
                  <td><Link href={`/vertrieb/${a.id}`}>{a.firma}</Link><div className="small muted">{a.ansprechpartner}</div></td>
                  <td className="small">{a.stromKwh ? `Strom ${kwh(a.stromKwh)}` : ""}{a.stromKwh && a.gasKwh ? " · " : ""}{a.gasKwh ? `Gas ${kwh(a.gasKwh)}` : ""}</td>
                  <td>{a.plz}</td>
                  <td><span className={`badge ${a.status === "GEWONNEN" ? "ok" : a.status === "VERLOREN" ? "err" : "warn"}`}>{inquiryStatusLabel[a.status]}</span></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
