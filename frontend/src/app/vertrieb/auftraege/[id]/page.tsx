"use client";
import Link from "next/link";
import { use, useEffect, useMemo, useState } from "react";
import { api, date, dateTime, eur, statusLabel, type AssistedDetail, type ConsentTyp, type OrderData, type OrderView } from "@/lib/api";
import { CONSENT_TEXT, OPTIONAL_CONSENTS, requiredConsents } from "@/lib/consents";
import { ErrorBox, Field, Item } from "@/components/ui";
import { OrderFields } from "@/components/OrderFields";

const KEYS: (keyof OrderData)[] = ["tariffId", "jahresverbrauchKwh", "anrede", "titel", "vorname", "nachname", "firma",
  "geburtsdatum", "land", "plz", "ort", "strasse", "hausnummer", "telefonFestnetz", "telefonMobil", "fax", "email",
  "zahlungsart", "kontoinhaber", "bic", "rechnungsadresseAbweichend", "wechselart", "wunschtermin", "zaehlernummer",
  "maloId", "meloId", "messstellenbetreiber", "vorversorger", "vorversorgerKundennr", "altvertragGekuendigtZum", "rechnungPerPost"];
const toData = (o: OrderView) => Object.fromEntries(KEYS.map((k) => [k, (o as unknown as Record<string, unknown>)[k] ?? undefined])) as unknown as OrderData;

export default function Page({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params);
  const [det, setDet] = useState<AssistedDetail | null>(null);
  const [d, setD] = useState<OrderData | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  // Offline-Abschluss
  const [c, setC] = useState<Partial<Record<ConsentTyp, boolean>>>({});
  const [name, setName] = useState("");
  const [am, setAm] = useState(new Date().toISOString().slice(0, 10));
  const [file, setFile] = useState<File | null>(null);
  const idemKey = useMemo(() => crypto.randomUUID(), []);

  async function load() {
    const x = await api<AssistedDetail>(`/vertrieb/auftraege/${id}`);
    setDet(x); setD(toData(x.auftrag));
  }
  useEffect(() => { load().catch(setError); }, [id]); // eslint-disable-line react-hooks/exhaustive-deps

  async function save(e: React.FormEvent) {
    e.preventDefault(); setBusy(true); setError(null); setNotice(null);
    try { await api(`/vertrieb/auftraege/${id}`, { method: "PUT", json: d }); await load(); setNotice("Gespeichert."); }
    catch (err) { setError(err); } finally { setBusy(false); }
  }

  async function submit(e: React.FormEvent) {
    e.preventDefault(); if (!file) return;
    setBusy(true); setError(null); setNotice(null);
    const fd = new FormData();
    fd.append("unterschriftName", name); fd.append("unterschriebenAm", am); fd.append("datei", file);
    Object.entries(c).filter(([, v]) => v).forEach(([k]) => fd.append("einwilligungen", k));
    try {
      await api(`/vertrieb/auftraege/${id}/offline`, { method: "POST", body: fd, headers: { "Idempotency-Key": idemKey } });
      await load(); setNotice("Auftrag eingereicht. Der Kunde erhält die Bestätigung und eine Einladung zum Kundenkonto per E-Mail.");
    } catch (err) { setError(err); } finally { setBusy(false); }
  }

  if (!det || !d) return error ? <ErrorBox error={error} /> : <p className="muted">Lädt …</p>;
  const o = det.auftrag;
  const req = requiredConsents(o);
  const ready = det.fehlendeAngaben.length === 0 && !!file && name.trim().length > 3 && req.every((r) => c[r]);
  const box = (t: ConsentTyp, pflicht: boolean) => (
    <label key={t} className="check"><input type="checkbox" checked={!!c[t]} onChange={(e) => setC({ ...c, [t]: e.target.checked })} />
      <span>{CONSENT_TEXT[t]}{pflicht && <span className="muted"> (Pflicht)</span>}</span></label>
  );

  return (
    <>
      <p><Link href="/vertrieb/auftraege">‹ Alle erfassten Aufträge</Link></p>
      <h1>{o.vorname} {o.nachname}</h1>
      <p className="lead">{o.sparte === "STROM" ? "Strom" : "Gas"} · {o.plz} {o.ort} · <span className={`badge ${o.status === "ENTWURF" ? "warn" : "ok"}`}>{statusLabel[o.status]}</span></p>
      {notice && <div className="alert info" role="status">{notice}</div>}
      <ErrorBox error={error} />

      {o.status !== "ENTWURF" ? (
        <div className="card stack">
          <Item k="Vertragskennung"><code>{o.vertragskennung}</code></Item>
          <Item k="Abschluss">{o.signaturweg === "OFFLINE" ? "Unterschrift auf Papier" : "Online"} · {o.unterschriftName}</Item>
          <Item k="Eingereicht">{dateTime(o.eingereichtAm)}</Item>
          <Item k="Abschlag">{eur(o.abschlagEur)}/Monat</Item>
          {o.widerrufBis && <Item k="Widerruf möglich bis">{date(o.widerrufBis)}</Item>}
          {o.unterschriftDokumentId && <a className="btn secondary small" href={`/api/vertrieb/auftraege/${id}/scan`}>Unterschriebenen Scan ansehen</a>}
        </div>
      ) : (<>
        <ol className="steps" aria-label="Ablauf">
          <li aria-current={det.fehlendeAngaben.length > 0 ? "step" : undefined}>1. Angaben vervollständigen</li>
          <li aria-current={det.fehlendeAngaben.length === 0 ? "step" : undefined}>2. Formular drucken und unterschreiben lassen</li>
          <li>3. Scan hochladen</li>
        </ol>
        <form className="card stack" onSubmit={save}>
          <OrderFields d={d} setD={(f) => setD((x) => f(x!))} />
          {det.fehlendeAngaben.length > 0 && (
            <div className="alert warn" role="status"><strong>Noch offen:</strong> {det.fehlendeAngaben.join(", ")}</div>
          )}
          <button className="btn secondary" disabled={busy}>Speichern</button>
        </form>

        <div className="card stack">
          <h2 style={{ marginTop: 0 }}>Formular und Unterschrift</h2>
          {det.fehlendeAngaben.length > 0 ? <p className="muted">Das Formular kann gedruckt werden, sobald alle Angaben vollständig sind.</p> : (<>
            <p className="small muted">Das Formular enthält Vertragszusammenfassung, Widerrufsbelehrung und alle Erklärungen zum Ankreuzen. Lassen Sie es vom Kunden ankreuzen und unterschreiben; übernehmen Sie die Kreuze dann hier.</p>
            <a className="btn secondary" href={`/api/vertrieb/auftraege/${id}/formular`}>Auftragsformular (PDF) herunterladen</a>
            <form className="stack" onSubmit={submit}>
              <fieldset className="stack"><legend>Auf dem Formular angekreuzt</legend>
                {req.map((t) => box(t, true))}
                {OPTIONAL_CONSENTS.map((t) => box(t, false))}
              </fieldset>
              <div className="grid-2">
                <Field label="Unterschrieben von" required value={name} onChange={(e) => setName(e.target.value)} hint={`Muss der Vertragspartner sein: ${o.vorname} ${o.nachname}`} />
                <Field label="Unterschrieben am" type="date" required value={am} onChange={(e) => setAm(e.target.value)} />
              </div>
              <label className="field"><span>Scan des unterschriebenen Formulars (PDF, max. 10 MB) *</span>
                <input type="file" accept="application/pdf" required onChange={(e) => setFile(e.target.files?.[0] ?? null)} /></label>
              <button className="btn" disabled={!ready || busy}>{busy ? "Wird eingereicht …" : "Auftrag einreichen"}</button>
            </form>
          </>)}
        </div>
      </>)}
    </>
  );
}
