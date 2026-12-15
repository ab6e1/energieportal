"use client";
import Link from "next/link";
import { Suspense, useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { api, type LoginResult } from "@/lib/api";
import { useSession } from "@/lib/session";
import { ErrorBox, Field } from "@/components/ui";
import { MfaSetup } from "@/components/MfaSetup";

export default function Page() { return <Suspense><Login /></Suspense>; }

function Login() {
  const router = useRouter();
  const next = useSearchParams().get("next") ?? "/konto";
  const { refresh } = useSession();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [code, setCode] = useState("");
  const [stage, setStage] = useState<"password" | "MFA_REQUIRED" | "MFA_SETUP_REQUIRED">("password");
  const [error, setError] = useState<unknown>(null);

  async function finish(r: LoginResult) {
    if (r.status !== "OK") { setStage(r.status); return; }
    await refresh();
    const safe = next.startsWith("/") && !next.startsWith("//") ? next : "/konto";
    router.push(r.user?.staff && safe === "/konto" ? "/backoffice" : safe);
  }

  async function submitPassword(e: React.FormEvent) {
    e.preventDefault(); setError(null);
    try { await finish(await api<LoginResult>("/auth/login", { method: "POST", json: { email, password } })); }
    catch (err) { setError(err); }
  }

  async function submitCode(e: React.FormEvent) {
    e.preventDefault(); setError(null);
    try { await finish(await api<LoginResult>("/auth/mfa", { method: "POST", json: { code } })); }
    catch (err) { setError(err); setCode(""); }
  }

  return (
    <div style={{ maxWidth: 460, margin: "0 auto" }}>
      <h1>Anmelden</h1>
      <div className="card stack">
        <ErrorBox error={error} />
        {stage === "password" && (
          <form className="stack" onSubmit={submitPassword}>
            <Field label="E-Mail" type="email" autoComplete="username" required value={email} onChange={(e) => setEmail(e.target.value)} />
            <Field label="Passwort" type="password" autoComplete="current-password" required value={password} onChange={(e) => setPassword(e.target.value)} />
            <button className="btn">Anmelden</button>
            <p className="small muted"><Link href="/passwort-vergessen">Passwort vergessen?</Link></p>
            <p className="small muted">Noch kein Konto? <Link href={`/registrieren?next=${encodeURIComponent(next)}`}>Jetzt registrieren</Link></p>
          </form>
        )}
        {stage === "MFA_REQUIRED" && (
          <form className="stack" onSubmit={submitCode}>
            <h3>Bestätigungscode</h3>
            <p className="small muted">Geben Sie den 6-stelligen Code aus Ihrer Authenticator-App ein.</p>
            <label className="field"><span>Code</span>
              <input className="code-input" inputMode="numeric" autoComplete="one-time-code" pattern="\d{6}" maxLength={6} required autoFocus
                value={code} onChange={(e) => setCode(e.target.value.replace(/\D/g, ""))} /></label>
            <button className="btn" disabled={code.length !== 6}>Bestätigen</button>
          </form>
        )}
        {stage === "MFA_SETUP_REQUIRED" && (<>
          <h3>Zwei-Faktor-Anmeldung einrichten</h3>
          <p className="small muted">Für Mitarbeiterkonten ist die Zwei-Faktor-Anmeldung vorgeschrieben.</p>
          <MfaSetup onDone={finish} />
        </>)}
      </div>
    </div>
  );
}
