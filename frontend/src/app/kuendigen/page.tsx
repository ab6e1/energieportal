"use client";
import { Suspense, useEffect, useState } from "react";
import { useSearchParams } from "next/navigation";
import { api, type Receipt } from "@/lib/api";
import { useSession } from "@/lib/session";
import { ErrorBox, Field, Segmented } from "@/components/ui";
import { ReceiptView } from "@/components/Receipt";

/**
 * Bestätigungsseite der Kündigungsschaltfläche (§ 312k Abs. 2 BGB): ohne Anmeldung erreichbar
 * (KG Berlin, 18.11.2025, 5 UKl 10/25), mit Kündigungsart, Identifikation, Vertrag, Zeitpunkt und Kanal.
 */
export default function Page() { return <Suspense><Kuendigung /></Suspense>; }

function Kuendigung() {
  const sp = useSearchParams();
  const { user } = useSession();
  const [art, setArt] = useState<"ORDENTLICH" | "AUSSERORDENTLICH">("ORDENTLICH");
  const [zeit, setZeit] = useState<"NAECHSTMOEGLICH" | "DATUM">("NAECHSTMOEGLICH");
  const [f, setF] = useState({ name: "", vertragskennung: sp.get("kennung") ?? "", anschrift: "", email: "", kuendigungZum: "", grund: "" });
  const [receipt, setReceipt] = useState<Receipt | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);
  const set = (k: keyof typeof f) => (e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => setF({ ...f, [k]: e.target.value });

  useEffect(() => {
    if (user) setF((x) => ({ ...x, name: x.name || `${user.vorname} ${user.nachname}`, email: x.email || user.email }));
  }, [user]);

  async function submit(e: React.FormEvent) {
    e.preventDefault(); setBusy(true); setError(null);
    try {
      setReceipt(await api<Receipt>("/public/kuendigung", {
        method: "POST",
        json: { ...f, kuendigungsart: art, kuendigungZum: zeit === "DATUM" ? f.kuendigungZum : null, grund: art === "AUSSERORDENTLICH" ? f.grund : null },
      }));
    } catch (err) { setError(err); } finally { setBusy(false); }
  }

  if (receipt) return (<><h1>Kündigung eingegangen</h1><ReceiptView r={receipt} title="Ihre Kündigung ist bei uns eingegangen." /></>);

  return (
    <div style={{ maxWidth: 680 }}>
      <h1>Verträge kündigen</h1>
      <p className="lead">Kündigen Sie Ihren Strom- oder Gasvertrag direkt hier. Eine Anmeldung ist nicht nötig.</p>
      <form className="card stack" onSubmit={submit}>
        <ErrorBox error={error} />
        <div className="stack">
          <span className="small" style={{ fontWeight: 500 }}>Art der Kündigung</span>
          <Segmented label="Art der Kündigung" value={art} onChange={setArt}
            options={[["ORDENTLICH", "Ordentliche Kündigung"], ["AUSSERORDENTLICH", "Außerordentliche Kündigung"]]} />
        </div>
        {art === "AUSSERORDENTLICH" && (
          <label className="field"><span>Kündigungsgrund *</span>
            <textarea rows={3} required value={f.grund} onChange={set("grund")} placeholder="z. B. Preiserhöhung (Sonderkündigungsrecht) oder Umzug" /></label>
        )}
        <div className="grid-2">
          <Field label="Ihr Name" required autoComplete="name" value={f.name} onChange={set("name")} />
          <Field label="Vertragskennung" value={f.vertragskennung} onChange={set("vertragskennung")} hint="z. B. EP-7KQ2M9XA. Alternativ die Lieferanschrift angeben." />
        </div>
        <Field label="Lieferanschrift (falls keine Vertragskennung)" value={f.anschrift} onChange={set("anschrift")} autoComplete="street-address" />
        <div className="stack">
          <span className="small" style={{ fontWeight: 500 }}>Beendigung zum</span>
          <Segmented label="Zeitpunkt" value={zeit} onChange={setZeit} options={[["NAECHSTMOEGLICH", "Nächstmöglicher Zeitpunkt"], ["DATUM", "Bestimmtes Datum"]]} />
          {zeit === "DATUM" && <Field label="Datum" type="date" required value={f.kuendigungZum} onChange={set("kuendigungZum")} />}
        </div>
        <Field label="E-Mail für die Kündigungsbestätigung" type="email" required autoComplete="email" value={f.email} onChange={set("email")} />
        <div className="row" style={{ justifyContent: "flex-end" }}>
          <button className="btn danger" disabled={busy}>{busy ? "Wird gesendet …" : "Jetzt kündigen"}</button>
        </div>
      </form>
    </div>
  );
}
