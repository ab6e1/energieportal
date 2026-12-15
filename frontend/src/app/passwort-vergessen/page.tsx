"use client";
import Link from "next/link";
import { useState } from "react";
import { api } from "@/lib/api";
import { ErrorBox, Field } from "@/components/ui";

export default function Page() {
  const [email, setEmail] = useState("");
  const [sent, setSent] = useState(false);
  const [error, setError] = useState<unknown>(null);
  async function submit(e: React.FormEvent) {
    e.preventDefault(); setError(null);
    try { await api("/auth/password-reset/request", { method: "POST", json: { email } }); setSent(true); } catch (err) { setError(err); }
  }
  return (
    <div style={{ maxWidth: 460, margin: "0 auto" }}>
      <h1>Passwort vergessen</h1>
      <div className="card stack">
        <ErrorBox error={error} />
        {sent ? (
          // Bewusst gleiche Antwort, ob ein Konto existiert oder nicht (keine Konto-Aufzählung).
          <div className="alert info" role="status">Wenn zu dieser Adresse ein Konto besteht, haben wir einen Link zum Festlegen eines neuen Passworts gesendet. Er ist eine Stunde gültig.</div>
        ) : (
          <form className="stack" onSubmit={submit}>
            <Field label="E-Mail" type="email" autoComplete="username" required value={email} onChange={(e) => setEmail(e.target.value)} />
            <button className="btn">Link anfordern</button>
          </form>
        )}
        <p className="small muted"><Link href="/anmelden">Zurück zur Anmeldung</Link></p>
      </div>
    </div>
  );
}
