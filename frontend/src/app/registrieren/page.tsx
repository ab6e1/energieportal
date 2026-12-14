"use client";
import { Suspense, useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { api } from "@/lib/api";
import { useSession } from "@/lib/session";
import { ErrorBox, Field } from "@/components/ui";

export default function Page() { return <Suspense><Register /></Suspense>; }

function Register() {
  const router = useRouter();
  const next = useSearchParams().get("next") ?? "/konto";
  const { refresh } = useSession();
  const [f, setF] = useState({ vorname: "", nachname: "", email: "", password: "" });
  const [error, setError] = useState<unknown>(null);
  const set = (k: keyof typeof f) => (e: React.ChangeEvent<HTMLInputElement>) => setF({ ...f, [k]: e.target.value });

  async function submit(e: React.FormEvent) {
    e.preventDefault(); setError(null);
    try {
      await api("/auth/register", { method: "POST", json: f });
      await api("/auth/login", { method: "POST", json: { email: f.email, password: f.password } });
      await refresh();
      router.push(next.startsWith("/") ? next : "/konto");
    } catch (err) { setError(err); }
  }

  return (
    <div style={{ maxWidth: 520, margin: "0 auto" }}>
      <h1>Konto anlegen</h1>
      <p className="lead">Für Privatkunden. Gewerbekunden erhalten ihren Zugang über ihre Ansprechperson im Vertrieb.</p>
      <form className="card stack" onSubmit={submit}>
        <ErrorBox error={error} />
        <div className="grid-2">
          <Field label="Vorname" required autoComplete="given-name" value={f.vorname} onChange={set("vorname")} />
          <Field label="Nachname" required autoComplete="family-name" value={f.nachname} onChange={set("nachname")} />
        </div>
        <Field label="E-Mail" type="email" required autoComplete="email" value={f.email} onChange={set("email")} />
        <Field label="Passwort" type="password" required minLength={12} autoComplete="new-password" value={f.password}
          onChange={set("password")} hint="Mindestens 12 Zeichen." />
        <button className="btn">Registrieren</button>
      </form>
    </div>
  );
}
