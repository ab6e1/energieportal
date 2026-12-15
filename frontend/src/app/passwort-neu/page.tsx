"use client";
import Link from "next/link";
import { Suspense, useState } from "react";
import { useSearchParams } from "next/navigation";
import { api } from "@/lib/api";
import { ErrorBox, Field } from "@/components/ui";

export default function Page() { return <Suspense><NewPassword /></Suspense>; }

function NewPassword() {
  const sp = useSearchParams();
  const token = sp.get("token") ?? "";
  const einladung = sp.get("einladung") === "1";
  const [neu, setNeu] = useState("");
  const [wdh, setWdh] = useState("");
  const [done, setDone] = useState(false);
  const [error, setError] = useState<unknown>(null);
  async function submit(e: React.FormEvent) {
    e.preventDefault(); setError(null);
    if (neu !== wdh) { setError("Die Passwörter stimmen nicht überein."); return; }
    try { await api("/auth/password-reset", { method: "POST", json: { token, neu } }); setDone(true); } catch (err) { setError(err); }
  }
  return (
    <div style={{ maxWidth: 460, margin: "0 auto" }}>
      <h1>{einladung ? "Kundenkonto aktivieren" : "Neues Passwort festlegen"}</h1>
      {einladung && <p className="lead">Ihr Auftrag wurde von unserem Vertrieb erfasst. Legen Sie ein Passwort fest, um Vertrag, Dokumente und Status jederzeit einzusehen.</p>}
      <div className="card stack">
        <ErrorBox error={error} />
        {!token && <div className="alert err">Der Link ist unvollständig. <Link href="/passwort-vergessen">Neuen Link anfordern</Link></div>}
        {done ? (
          <div className="alert info" role="status">Ihr Passwort ist gespeichert. <Link href="/anmelden">Jetzt anmelden</Link></div>
        ) : token && (
          <form className="stack" onSubmit={submit}>
            <Field label="Neues Passwort" type="password" autoComplete="new-password" minLength={12} required value={neu} onChange={(e) => setNeu(e.target.value)} hint="Mindestens 12 Zeichen; keine naheliegenden Wörter." />
            <Field label="Passwort wiederholen" type="password" autoComplete="new-password" minLength={12} required value={wdh} onChange={(e) => setWdh(e.target.value)} />
            <button className="btn">Passwort speichern</button>
          </form>
        )}
      </div>
    </div>
  );
}
