"use client";
import { useEffect, useState } from "react";
import { api, dateTime, type Role, type UserRow } from "@/lib/api";
import { ErrorBox, Field } from "@/components/ui";

const ROLES: Role[] = ["PRIVATKUNDE", "GEWERBEKUNDE", "VERTRIEB", "BACKOFFICE", "ADMIN"];

export default function Benutzer() {
  const [rows, setRows] = useState<UserRow[]>([]);
  const [error, setError] = useState<unknown>(null);
  const [f, setF] = useState({ email: "", vorname: "", nachname: "", initialPasswort: "", roles: ["VERTRIEB"] as Role[] });
  const load = () => api<UserRow[]>("/admin/users").then(setRows).catch(setError);
  useEffect(() => { void load(); }, []);

  async function act(fn: () => Promise<unknown>) {
    setError(null);
    try { await fn(); await load(); } catch (e) { setError(e); }
  }

  return (
    <>
      <h1>Benutzerverwaltung</h1>
      <p className="lead">Mitarbeitende und Gewerbekunden anlegen. Mitarbeitende richten bei der ersten Anmeldung die Zwei-Faktor-Anmeldung ein.</p>
      <ErrorBox error={error} />
      <form className="card stack" onSubmit={(e) => { e.preventDefault(); void act(() => api("/admin/users", { method: "POST", json: f })); }}>
        <h3>Neues Konto</h3>
        <div className="grid-2">
          <Field label="Vorname" required value={f.vorname} onChange={(e) => setF({ ...f, vorname: e.target.value })} />
          <Field label="Nachname" required value={f.nachname} onChange={(e) => setF({ ...f, nachname: e.target.value })} />
          <Field label="E-Mail" type="email" required value={f.email} onChange={(e) => setF({ ...f, email: e.target.value })} />
          <Field label="Initialpasswort" type="password" minLength={12} required value={f.initialPasswort} onChange={(e) => setF({ ...f, initialPasswort: e.target.value })} hint="Bitte sicher übermitteln; Änderung im Konto möglich." />
        </div>
        <fieldset className="row" style={{ border: 0, padding: 0 }}>
          <legend className="small" style={{ fontWeight: 500 }}>Rollen</legend>
          {ROLES.map((r) => (
            <label key={r} className="check" style={{ padding: 0 }}>
              <input type="checkbox" checked={f.roles.includes(r)} onChange={(e) => setF({ ...f, roles: e.target.checked ? [...f.roles, r] : f.roles.filter((x) => x !== r) })} />
              <span>{r}</span>
            </label>
          ))}
        </fieldset>
        <button className="btn" style={{ justifySelf: "start" }}>Anlegen</button>
      </form>
      <div className="card" style={{ padding: 0, overflowX: "auto", marginTop: 24 }}>
        <table>
          <thead><tr><th>Name</th><th>Rollen</th><th>Status</th><th>Angelegt</th><th></th></tr></thead>
          <tbody>
            {rows.map((u) => (
              <tr key={u.id}>
                <td>{u.vorname} {u.nachname}<br /><span className="small muted">{u.email}</span></td>
                <td className="small">{u.roles.join(", ")}</td>
                <td>
                  <span className={`badge ${u.enabled ? "ok" : "err"}`}>{u.enabled ? "aktiv" : "deaktiviert"}</span>{" "}
                  {u.mfaEnabled && <span className="badge">2FA</span>}{" "}
                  {u.lockedUntil && new Date(u.lockedUntil) > new Date() && <span className="badge warn">gesperrt</span>}
                </td>
                <td className="small">{dateTime(u.createdAt)}</td>
                <td className="row">
                  <button className="btn small secondary" onClick={() => act(() => api(`/admin/users/${u.id}`, { method: "POST", json: { aktion: u.enabled ? "DISABLE" : "ENABLE" } }))}>{u.enabled ? "Deaktivieren" : "Aktivieren"}</button>
                  {u.lockedUntil && <button className="btn small secondary" onClick={() => act(() => api(`/admin/users/${u.id}`, { method: "POST", json: { aktion: "UNLOCK" } }))}>Entsperren</button>}
                  {u.mfaEnabled && <button className="btn small secondary" onClick={() => act(() => api(`/admin/users/${u.id}`, { method: "POST", json: { aktion: "RESET_MFA" } }))}>2FA zurücksetzen</button>}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}
