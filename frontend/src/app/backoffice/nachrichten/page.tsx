"use client";
import { useEffect, useState } from "react";
import { api, dateTime } from "@/lib/api";
import { ErrorBox } from "@/components/ui";

type Msg = { id: string; empfaenger: string; betreff: string; status: string; versuche: number; letzterFehler: string | null; createdAt: string; gesendetAm: string | null };

export default function Nachrichten() {
  const [rows, setRows] = useState<Msg[] | null>(null);
  const [error, setError] = useState<unknown>(null);
  useEffect(() => { api<Msg[]>("/backoffice/messages").then(setRows).catch(setError); }, []);
  return (
    <>
      <h1>Nachrichten</h1>
      <p className="lead">Protokoll aller ausgehenden E-Mails (Bestätigungen in Textform).</p>
      <ErrorBox error={error} />
      <div className="card" style={{ padding: 0, overflowX: "auto" }}>
        <table>
          <thead><tr><th>Erstellt</th><th>Empfänger</th><th>Betreff</th><th>Status</th></tr></thead>
          <tbody>
            {rows?.map((m) => (
              <tr key={m.id}>
                <td>{dateTime(m.createdAt)}</td><td>{m.empfaenger}</td><td>{m.betreff}</td>
                <td><span className={`badge ${m.status === "FEHLER" ? "err" : m.status === "OFFEN" ? "warn" : "ok"}`}>{m.status.toLowerCase()}</span>
                  {m.letzterFehler && <div className="small muted">{m.letzterFehler}</div>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}
