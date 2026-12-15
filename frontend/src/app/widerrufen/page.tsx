"use client";
import { Suspense, useEffect, useState } from "react";
import { useSearchParams } from "next/navigation";
import { api, type Receipt } from "@/lib/api";
import { useSession } from "@/lib/session";
import { ErrorBox, Field } from "@/components/ui";
import { ReceiptView } from "@/components/Receipt";

/**
 * Widerrufsfunktion nach § 356a BGB: ohne Anmeldung erreichbar. Schritt 1: Name, Vertragsangaben, E-Mail.
 * Schritt 2: Bestätigungsfunktion „Widerruf bestätigen“. Danach Eingangsbestätigung mit Datum und Uhrzeit.
 */
export default function Page() { return <Suspense><Widerruf /></Suspense>; }

function Widerruf() {
  const sp = useSearchParams();
  const { user } = useSession();
  const [f, setF] = useState({ name: "", vertragskennung: sp.get("kennung") ?? "", email: "" });
  const [step, setStep] = useState<"form" | "confirm">("form");
  const [receipt, setReceipt] = useState<Receipt | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (user) setF((x) => ({ ...x, name: x.name || `${user.vorname} ${user.nachname}`, email: x.email || user.email }));
  }, [user]);

  async function send() {
    setBusy(true); setError(null);
    try { setReceipt(await api<Receipt>("/public/widerruf", { method: "POST", json: f })); }
    catch (e) { setError(e); setStep("form"); } finally { setBusy(false); }
  }

  if (receipt) return (<><h1>Widerruf eingegangen</h1><ReceiptView r={receipt} title="Ihr Widerruf ist bei uns eingegangen." /></>);

  return (
    <div style={{ maxWidth: 620 }}>
      <h1>Vertrag widerrufen</h1>
      <p className="lead">Sie können Ihre Vertragserklärung innerhalb der Widerrufsfrist ohne Angabe von Gründen widerrufen. Eine Anmeldung ist nicht nötig.</p>
      <ErrorBox error={error} />
      {step === "form" ? (
        <form className="card stack" onSubmit={(e) => { e.preventDefault(); setStep("confirm"); }}>
          <Field label="Ihr Name" required autoComplete="name" value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} />
          <Field label="Vertragskennung" required value={f.vertragskennung} onChange={(e) => setF({ ...f, vertragskennung: e.target.value })}
            hint="Steht in Ihrer Auftragsbestätigung, z. B. EP-7KQ2M9XA." />
          <Field label="E-Mail für die Eingangsbestätigung" type="email" required autoComplete="email" value={f.email} onChange={(e) => setF({ ...f, email: e.target.value })} />
          <button className="btn">Weiter</button>
        </form>
      ) : (
        <div className="card stack">
          <h3>Bitte prüfen</h3>
          <div className="group">
            <div className="item"><span>Name</span><span>{f.name}</span></div>
            <div className="item"><span>Vertragskennung</span><span>{f.vertragskennung}</span></div>
            <div className="item"><span>Bestätigung an</span><span>{f.email}</span></div>
          </div>
          <p className="small">Mit Klick auf „Widerruf bestätigen“ widerrufen Sie den oben genannten Vertrag.</p>
          <div className="row" style={{ justifyContent: "space-between" }}>
            <button className="btn plain" onClick={() => setStep("form")}>Ändern</button>
            <button className="btn danger" disabled={busy} onClick={send}>{busy ? "Wird gesendet …" : "Widerruf bestätigen"}</button>
          </div>
        </div>
      )}
    </div>
  );
}
