"use client";
import { useEffect, useState } from "react";
import QRCode from "qrcode";
import { api, type LoginResult } from "@/lib/api";
import { ErrorBox } from "./ui";

/** Einrichtung der Zwei-Faktor-Anmeldung (TOTP, RFC 6238) mit QR-Code für Authenticator-Apps. */
export function MfaSetup({ onDone }: { onDone: (r: LoginResult) => void }) {
  const [secret, setSecret] = useState<string | null>(null);
  const [qr, setQr] = useState<string | null>(null);
  const [code, setCode] = useState("");
  const [error, setError] = useState<unknown>(null);

  useEffect(() => {
    api<{ secret: string; otpauthUri: string }>("/auth/mfa/setup").then(async (r) => {
      setSecret(r.secret);
      setQr(await QRCode.toDataURL(r.otpauthUri, { margin: 1, width: 200 }));
    }).catch(setError);
  }, []);

  async function confirm(e: React.FormEvent) {
    e.preventDefault(); setError(null);
    try { onDone(await api<LoginResult>("/auth/mfa/setup", { method: "POST", json: { code } })); } catch (err) { setError(err); }
  }

  return (
    <form className="stack" onSubmit={confirm}>
      <p>Scannen Sie den Code mit einer Authenticator-App (z. B. Apple Passwörter, Google Authenticator, 2FAS) und geben Sie den angezeigten 6-stelligen Code ein.</p>
      <ErrorBox error={error} />
      {qr && <div className="qr"><img src={qr} alt="QR-Code für die Authenticator-App" width={200} height={200} /></div>}
      {secret && <p className="small muted">Manuelle Eingabe: <code data-testid="mfa-secret">{secret}</code></p>}
      <label className="field"><span>Code aus der App</span>
        <input className="code-input" inputMode="numeric" autoComplete="one-time-code" pattern="\d{6}" maxLength={6} required
          value={code} onChange={(e) => setCode(e.target.value.replace(/\D/g, ""))} /></label>
      <button className="btn" disabled={code.length !== 6}>Bestätigen</button>
    </form>
  );
}
