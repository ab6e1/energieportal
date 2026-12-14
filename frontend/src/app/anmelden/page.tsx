"use client";
import Link from "next/link";
import { Suspense, useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { api } from "@/lib/api";
import { useSession } from "@/lib/session";
import { ErrorBox, Field } from "@/components/ui";

export default function Page() { return <Suspense><Login /></Suspense>; }

function Login() {
  const router = useRouter();
  const next = useSearchParams().get("next") ?? "/konto";
  const { refresh } = useSession();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<unknown>(null);

  async function submit(e: React.FormEvent) {
    e.preventDefault(); setError(null);
    try {
      await api("/auth/login", { method: "POST", json: { email, password } });
      await refresh();
      router.push(next.startsWith("/") ? next : "/konto");
    } catch (err) { setError(err); }
  }

  return (
    <div style={{ maxWidth: 440, margin: "0 auto" }}>
      <h1>Anmelden</h1>
      <form className="card stack" onSubmit={submit}>
        <ErrorBox error={error} />
        <Field label="E-Mail" type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
        <Field label="Passwort" type="password" autoComplete="current-password" required value={password} onChange={(e) => setPassword(e.target.value)} />
        <button className="btn">Anmelden</button>
        <p className="small muted">Noch kein Konto? <Link href={`/registrieren?next=${encodeURIComponent(next)}`}>Jetzt registrieren</Link></p>
      </form>
    </div>
  );
}
