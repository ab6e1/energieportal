"use client";
import Link from "next/link";
import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { api, ct, dateTime, eur, statusLabel, type OrderView, type Sparte, type TariffView } from "@/lib/api";
import { useSession } from "@/lib/session";
import { ErrorBox, Field, Segmented, Select } from "@/components/ui";

/** Aufträge, die der Vertrieb für Kunden erfasst (Telefon, Hausbesuch, Messe) – mit Abschluss auf Papier. */
export default function Page() {
  const { user } = useSession();
  const router = useRouter();
  const [list, setList] = useState<OrderView[] | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [q, setQ] = useState({ plz: "", sparte: "STROM" as Sparte, kwh: 3500 });
  const [tariffs, setTariffs] = useState<TariffView[] | null>(null);
  const [tariffId, setTariffId] = useState("");
  const [k, setK] = useState({ anrede: "", vorname: "", nachname: "", email: "" });
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (user === null) router.replace("/anmelden?next=/vertrieb/auftraege");
    if (user) api<OrderView[]>("/vertrieb/auftraege").then(setList).catch(setError);
  }, [user, router]);

  async function search(e: React.FormEvent) {
    e.preventDefault(); setError(null); setTariffId("");
    try { setTariffs(await api<TariffView[]>(`/tariffs?plz=${encodeURIComponent(q.plz)}&sparte=${q.sparte}&verbrauchKwh=${q.kwh}`)); }
    catch (err) { setError(err); }
  }

  async function create(e: React.FormEvent) {
    e.preventDefault(); setBusy(true); setError(null);
    try {
      const o = await api<OrderView>("/vertrieb/auftraege", { method: "POST", json: {
        tariffId, jahresverbrauchKwh: q.kwh, plz: q.plz, land: "DE", ...k,
        zahlungsart: "LASTSCHRIFT", wechselart: "LIEFERANTENWECHSEL", rechnungPerPost: false } });
      router.push(`/vertrieb/auftraege/${o.id}`);
    } catch (err) { setError(err); setBusy(false); }
  }

  if (!user) return <p className="muted">Lädt …</p>;
  return (
    <>
      <h1>Aufträge erfassen</h1>
      <p className="lead">Für Kunden am Telefon, beim Hausbesuch oder auf der Messe. Der Kunde unterschreibt das vorausgefüllte Formular auf Papier; nach dem Hochladen des Scans geht der Auftrag in die Übergabe.</p>
      <ErrorBox error={error} />

      <div className="card stack">
        <h2 style={{ marginTop: 0 }}>Neuer Auftrag</h2>
        <form className="grid-3" onSubmit={search} style={{ alignItems: "end" }}>
          <Field label="Postleitzahl" required inputMode="numeric" maxLength={5} pattern="\d{5}" value={q.plz} onChange={(e) => setQ({ ...q, plz: e.target.value })} />
          <Field label="Jahresverbrauch (kWh)" type="number" min={1} required value={q.kwh} onChange={(e) => setQ({ ...q, kwh: Number(e.target.value) })} />
          <div className="stack" style={{ gap: 8 }}>
            <Segmented label="Sparte" value={q.sparte} onChange={(s) => setQ({ ...q, sparte: s })} options={[["STROM", "Strom"], ["GAS", "Gas"]]} />
            <button className="btn secondary">Tarife suchen</button>
          </div>
        </form>
        {tariffs && tariffs.length === 0 && <p className="muted">Für diese Postleitzahl ist kein Tarif verfügbar.</p>}
        {tariffs && tariffs.length > 0 && (
          <div className="group" role="radiogroup" aria-label="Tarif">
            {tariffs.map((t) => (
              <label key={t.id} className="item" style={{ cursor: "pointer", alignItems: "center" }}>
                <span><input type="radio" name="tarif" value={t.id} checked={tariffId === t.id} onChange={() => setTariffId(t.id)} />{" "}
                  <strong style={{ color: "var(--text)" }}>{t.tarifname}</strong> · {t.lieferantName}
                  <br /><span className="small">{ct(t.arbeitspreisCtKwh)} · {eur(t.grundpreisEurMonat)}/Monat · {t.laufzeitMonate} Monate</span></span>
                <span>{t.preis && <><strong>{eur(t.preis.abschlagEurMonat)}</strong>/Monat</>}</span>
              </label>
            ))}
          </div>
        )}
        {tariffId && (
          <form className="stack" onSubmit={create}>
            <div className="grid-3">
              <Select label="Anrede" required value={k.anrede} onChange={(v) => setK({ ...k, anrede: v })} options={[["Frau", "Frau"], ["Herr", "Herr"], ["Divers", "Divers"]]} />
              <Field label="Vorname" required value={k.vorname} onChange={(e) => setK({ ...k, vorname: e.target.value })} />
              <Field label="Nachname" required value={k.nachname} onChange={(e) => setK({ ...k, nachname: e.target.value })} />
            </div>
            <Field label="E-Mail des Kunden" type="email" required value={k.email} onChange={(e) => setK({ ...k, email: e.target.value })}
              hint="Gibt es noch kein Konto, wird eines angelegt; der Kunde erhält nach der Einreichung eine Einladung." />
            <button className="btn" disabled={busy}>Auftrag anlegen</button>
          </form>
        )}
      </div>

      <h2>Meine erfassten Aufträge</h2>
      {list && list.length === 0 && <p className="muted">Noch keine Aufträge erfasst.</p>}
      {list && list.length > 0 && (
        <div className="group">
          {list.map((o) => (
            <Link key={o.id} href={`/vertrieb/auftraege/${o.id}`} className="item" style={{ alignItems: "center" }}>
              <span><strong style={{ color: "var(--text)" }}>{o.vorname} {o.nachname}</strong> · {o.sparte === "STROM" ? "Strom" : "Gas"} · {o.plz} {o.ort}
                <br /><span className="small">angelegt {dateTime(o.createdAt)}{o.vertragskennung ? ` · ${o.vertragskennung}` : ""}</span></span>
              <span className={`badge ${o.status === "ENTWURF" ? "warn" : o.status === "ANGENOMMEN" ? "ok" : ""}`}>{statusLabel[o.status]}</span>
            </Link>
          ))}
        </div>
      )}
    </>
  );
}
