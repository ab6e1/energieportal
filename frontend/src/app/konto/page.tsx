"use client";
import Link from "next/link";
import { Suspense, useEffect, useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { api, date, dateTime, eur, statusLabel, type Declaration, type DocumentRow, type OrderView } from "@/lib/api";
import { useSession } from "@/lib/session";
import { ErrorBox, Field } from "@/components/ui";
import { MfaSetup } from "@/components/MfaSetup";

export default function Page() { return <Suspense><Konto /></Suspense>; }

const typLabel = { WIDERRUF: "Widerruf", KUENDIGUNG: "Kündigung", LOESCHUNG: "Löschantrag" } as const;

function Konto() {
  const { user } = useSession();
  const router = useRouter();
  const bestellt = useSearchParams().get("bestellt");
  const [orders, setOrders] = useState<OrderView[] | null>(null);
  const [docs, setDocs] = useState<DocumentRow[]>([]);
  const [decls, setDecls] = useState<Declaration[]>([]);
  const [error, setError] = useState<unknown>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [pw, setPw] = useState({ aktuell: "", neu: "" });
  const [mfa, setMfa] = useState(false);

  async function load() {
    try {
      const [o, d, x] = await Promise.all([api<OrderView[]>("/orders"), api<DocumentRow[]>("/documents"), api<Declaration[]>("/me/declarations")]);
      setOrders(o); setDocs(d); setDecls(x);
    } catch (e) { setError(e); }
  }

  useEffect(() => {
    if (user === null) router.replace("/anmelden?next=/konto");
    if (user) void load();
  }, [user, router]); // eslint-disable-line react-hooks/exhaustive-deps

  // Die PDF-Bestätigung entsteht asynchron; kurz nach der Bestellung einmal nachladen.
  useEffect(() => { if (bestellt) { const t = setTimeout(() => void load(), 2500); return () => clearTimeout(t); } }, [bestellt]); // eslint-disable-line react-hooks/exhaustive-deps

  async function act(fn: () => Promise<unknown>, msg: string) {
    setError(null); setNotice(null);
    try { await fn(); setNotice(msg); await load(); } catch (e) { setError(e); }
  }

  if (!user) return <p className="muted">Lädt …</p>;
  return (
    <>
      <h1>Hallo {user.vorname}</h1>
      <p className="lead">Ihre Aufträge, Dokumente und Einstellungen.</p>
      {bestellt && <div className="alert info" role="status">Vielen Dank! Ihr Auftrag ist eingegangen. Die Bestätigung mit Vertragszusammenfassung senden wir Ihnen per E-Mail.</div>}
      {notice && <div className="alert info" role="status">{notice}</div>}
      <ErrorBox error={error} />

      <h2>Aufträge und Verträge</h2>
      {orders && orders.length === 0 && <div className="card">Noch keine Aufträge. <Link href="/tarife">Tarife vergleichen</Link></div>}
      {orders && orders.length > 0 && (
        <div className="group">
          {orders.map((o) => (
            <div key={o.id} className="item" style={{ alignItems: "center", flexWrap: "wrap" }}>
              <span>
                <strong style={{ color: "var(--text)" }}>{o.sparte === "STROM" ? "Strom" : "Gas"}</strong> · {o.plz} {o.ort}
                {o.vertragskennung && <> · <code>{o.vertragskennung}</code></>}
                <br /><span className="small">angelegt {dateTime(o.createdAt)}{o.abschlagEur ? ` · ${eur(o.abschlagEur)}/Monat` : ""}</span>
              </span>
              <span>
                <span className={`badge ${o.status === "ANGENOMMEN" ? "ok" : ["ABGELEHNT", "WIDERRUFEN", "GEKUENDIGT"].includes(o.status) ? "err" : o.status === "ENTWURF" ? "warn" : ""}`}>{statusLabel[o.status]}</span>
                <br />
                {o.status === "ENTWURF" && <Link className="small" href={`/bestellen?auftrag=${o.id}`}>Weiter bearbeiten</Link>}
                {o.widerrufbar && o.vertragskennung && <Link className="small" href={`/widerrufen?kennung=${o.vertragskennung}`}>Widerrufen{o.entschiedenAm ? ` (bis ${date(o.widerrufBis)})` : ""}</Link>}
                {o.status === "ANGENOMMEN" && o.vertragskennung && <> · <Link className="small" href={`/kuendigen?kennung=${o.vertragskennung}`}>Kündigen</Link></>}
              </span>
              {o.status !== "ENTWURF" && <Timeline o={o} />}
            </div>
          ))}
        </div>
      )}

      <h2>Dokumente</h2>
      {docs.length === 0 ? <p className="muted">Noch keine Dokumente.</p> : (
        <div className="group">
          {docs.map((d) => (
            <div key={d.id} className="item" style={{ alignItems: "center" }}>
              <span>{d.dateiname}<br /><span className="small">{dateTime(d.createdAt)} · {(d.groesse / 1024).toFixed(0)} KB</span></span>
              <span><a className="btn small secondary" href={`/api/documents/${d.id}`}>Herunterladen</a></span>
            </div>
          ))}
        </div>
      )}

      {decls.length > 0 && (<>
        <h2>Ihre Erklärungen</h2>
        <div className="group">
          {decls.map((d) => (
            <div key={d.id} className="item">
              <span>{typLabel[d.typ]} {d.vertragskennung && <code>{d.vertragskennung}</code>}<br /><span className="small">eingegangen {dateTime(d.eingangAm)}</span></span>
              <span><span className={`badge ${d.status === "ERLEDIGT" ? "ok" : "warn"}`}>{d.status.toLowerCase()}</span></span>
            </div>
          ))}
        </div>
      </>)}

      <h2>Sicherheit</h2>
      <div className="grid-2">
        <form className="card stack" onSubmit={(e) => { e.preventDefault(); void act(() => api("/auth/password", { method: "POST", json: pw }), "Passwort geändert."); setPw({ aktuell: "", neu: "" }); }}>
          <h3>Passwort ändern</h3>
          <Field label="Aktuelles Passwort" type="password" autoComplete="current-password" required value={pw.aktuell} onChange={(e) => setPw({ ...pw, aktuell: e.target.value })} />
          <Field label="Neues Passwort" type="password" autoComplete="new-password" minLength={12} required value={pw.neu} onChange={(e) => setPw({ ...pw, neu: e.target.value })} hint="Mindestens 12 Zeichen." />
          <button className="btn secondary">Ändern</button>
        </form>
        <div className="card stack">
          <h3>Zwei-Faktor-Anmeldung</h3>
          {!mfa ? (<>
            <p className="small muted">Schützt Ihr Konto zusätzlich mit einem Code aus einer Authenticator-App.</p>
            <button className="btn secondary" onClick={() => setMfa(true)}>Einrichten</button>
          </>) : <MfaSetup onDone={() => { setMfa(false); setNotice("Zwei-Faktor-Anmeldung ist eingerichtet."); }} />}
        </div>
      </div>

      <h2>Datenschutz</h2>
      <div className="grid-2">
        <div className="card stack">
          <h3>Meine Daten herunterladen</h3>
          <p className="small muted">Kopie Ihrer gespeicherten Daten als JSON-Datei (Art. 15 und 20 DSGVO).</p>
          <a className="btn secondary" href="/api/me/export">Daten herunterladen</a>
        </div>
        <div className="card stack">
          <h3>Löschung beantragen</h3>
          <p className="small muted">Daten mit gesetzlicher Aufbewahrungspflicht werden bis zum Fristende gesperrt statt gelöscht.</p>
          <button className="btn secondary" onClick={() => act(() => api("/me/deletion-request", { method: "POST", json: {} }), "Ihr Löschantrag ist eingegangen. Die Bestätigung kommt per E-Mail.")}>Löschung beantragen</button>
        </div>
      </div>
    </>
  );
}

/** Statusverlauf eines Auftrags: eingereicht → beim Lieferanten → Entscheidung (Annahme/Ablehnung/Widerruf/Kündigung). */
function Timeline({ o }: { o: OrderView }) {
  const order: OrderView["status"][] = ["EINGEREICHT", "UEBERGEBEN", "ANGENOMMEN"];
  const end = ["ABGELEHNT", "WIDERRUFEN", "GEKUENDIGT"].includes(o.status);
  const reached = end ? 2 : order.indexOf(o.status);
  const steps = [
    { label: o.signaturweg === "OFFLINE" ? "Auftrag unterschrieben (Papier)" : "Auftrag eingereicht", when: dateTime(o.eingereichtAm) },
    { label: "An Lieferanten übergeben", when: null },
    { label: end ? statusLabel[o.status] : "Vom Lieferanten angenommen", when: o.entschiedenAm ? dateTime(o.entschiedenAm) : null },
  ];
  return (
    <ol className="timeline" aria-label="Statusverlauf" style={{ flexBasis: "100%" }}>
      {steps.map((s, i) => (
        <li key={s.label} className={i <= reached ? (end && i === 2 ? "end" : "done") : ""} aria-current={i === reached ? "step" : undefined}>
          <span>{s.label}</span>{i <= reached && s.when && <span className="small"> · {s.when}</span>}
        </li>
      ))}
    </ol>
  );
}
