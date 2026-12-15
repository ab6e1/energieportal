"use client";
import { use, useCallback, useEffect, useState } from "react";
import { api, date, dateTime, eur, inquiryStatusLabel, kwh, offerStatusLabel, type Inquiry, type Meeting, type Offer } from "@/lib/api";
import { useSession } from "@/lib/session";
import { ErrorBox, Field, Item, Select } from "@/components/ui";
import { MeetingForm } from "@/components/MeetingForm";
import { MeetingList } from "@/components/MeetingList";

type Detail = { anfrage: Inquiry; angebote: Offer[] };
const inDays = (d: number) => new Date(Date.now() + d * 864e5).toISOString().slice(0, 10);

export default function AnfragePage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params);
  const { user } = useSession();
  const [d, setD] = useState<Detail | null>(null);
  const [meetings, setMeetings] = useState<Meeting[]>([]);
  const [dists, setDists] = useState<{ id: string; name: string }[]>([]);
  const [error, setError] = useState<unknown>(null);
  const [showMeeting, setShowMeeting] = useState(false);
  const [offline, setOffline] = useState<Record<string, { name: string; file: File | null }>>({});

  const load = useCallback(async () => {
    try {
      setD(await api<Detail>(`/vertrieb/anfragen/${id}`));
      setMeetings(await api<Meeting[]>(`/vertrieb/anfragen/${id}/termine`));
    } catch (e) { setError(e); }
  }, [id]);
  useEffect(() => { void load(); api<{ id: string; name: string }[]>("/vertrieb/distributions").then(setDists).catch(setError); }, [load]);

  async function act(fn: () => Promise<unknown>) {
    setError(null);
    try { await fn(); await load(); } catch (e) { setError(e); }
  }

  if (!d) return <><h1>Anfrage</h1><ErrorBox error={error} /></>;
  const a = d.anfrage;
  const closed = a.status === "GEWONNEN" || a.status === "VERLOREN";

  return (
    <>
      <h1>{a.firma}</h1>
      <p className="lead">{a.ansprechpartner} · <a href={`mailto:${a.email}`}>{a.email}</a>{a.telefon ? ` · ${a.telefon}` : ""}</p>
      <ErrorBox error={error} />
      <div className="grid-2">
        <section className="card stack">
          <div className="row" style={{ justifyContent: "space-between" }}>
            <h3 style={{ margin: 0 }}>Anfrage</h3>
            <span className={`badge ${a.status === "GEWONNEN" ? "ok" : a.status === "VERLOREN" ? "err" : "warn"}`}>{inquiryStatusLabel[a.status]}</span>
          </div>
          <div className="group">
            <Item k="Eingang">{dateTime(a.eingangAm)}</Item>
            <Item k="Standort">{a.plz} {a.ort ?? ""} · {a.abnahmestellen} Abnahmestelle(n)</Item>
            {a.stromKwh && <Item k="Strom">{kwh(a.stromKwh)}</Item>}
            {a.gasKwh && <Item k="Gas">{kwh(a.gasKwh)}</Item>}
            {a.nachricht && <Item k="Nachricht"><span style={{ whiteSpace: "pre-wrap" }}>{a.nachricht}</span></Item>}
            <Item k="Zuständig">{a.zugewiesenUserId ? (a.zugewiesenUserId === user?.id ? "Sie" : "anderer Mitarbeiter") : "niemand"}</Item>
          </div>
          {!closed && (
            <div className="row">
              {a.zugewiesenUserId !== user?.id && <button className="btn small secondary" onClick={() => act(() => api(`/vertrieb/anfragen/${id}/uebernehmen`, { method: "POST" }))}>Übernehmen</button>}
              <button className="btn small plain" onClick={() => act(() => api(`/vertrieb/anfragen/${id}/verloren`, { method: "POST" }))}>Als verloren markieren</button>
            </div>
          )}
        </section>
        <section className="card stack">
          <div className="row" style={{ justifyContent: "space-between" }}>
            <h3 style={{ margin: 0 }}>Beratungstermine</h3>
            {!closed && <button className="btn small secondary" onClick={() => setShowMeeting(!showMeeting)}>{showMeeting ? "Schließen" : "Termin planen"}</button>}
          </div>
          {showMeeting && <MeetingForm anfrageId={id} defaultGuest={{ name: a.ansprechpartner, email: a.email }} onCreated={() => { setShowMeeting(false); void load(); }} />}
          <MeetingList meetings={meetings} userId={user?.id} onChange={load} />
        </section>
      </div>

      <h2 style={{ marginTop: 32 }}>Angebote</h2>
      <div className="stack">
        {d.angebote.length === 0 && <div className="card muted">Noch kein Angebot.</div>}
        {d.angebote.map((o) => {
          const off = offline[o.id] ?? { name: "", file: null };
          return (
            <article key={o.id} className="card stack">
              <div className="row" style={{ justifyContent: "space-between" }}>
                <h3 style={{ margin: 0 }}>{o.nummer} · {o.sparte === "STROM" ? "Strom" : "Gas"} · {o.lieferant}</h3>
                <span className={`badge ${o.status === "ANGENOMMEN" ? "ok" : o.status === "VERSENDET" || o.status === "ENTWURF" ? "warn" : "err"}`}>{offerStatusLabel[o.status]}{o.annahmeWeg ? ` · ${o.annahmeWeg.toLowerCase()}` : ""}</span>
              </div>
              <div className="grid-3">
                <Item k="Arbeitspreis">{o.arbeitspreisCt} ct/kWh</Item>
                <Item k="Grundpreis">{eur(o.grundpreisEurMonat)}/Monat</Item>
                <Item k="Jahreskosten netto">{eur(o.jahreskostenNettoEur)}</Item>
                <Item k="Laufzeit">{o.laufzeitMonate} Monate</Item>
                <Item k="Gültig bis">{date(o.gueltigBis)}</Item>
                <Item k="Provision">{o.provisionEur != null ? eur(o.provisionEur) : "laut Regel"}</Item>
              </div>
              {o.annahmeName && <p className="small">Angenommen von {o.annahmeName} am {dateTime(o.entschiedenAm)}.</p>}
              <div className="row">
                {(o.status === "ENTWURF" || o.status === "VERSENDET") && <button className="btn small" onClick={() => act(() => api(`/vertrieb/angebote/${o.id}/versenden`, { method: "POST" }))}>{o.status === "ENTWURF" ? "Versenden" : "Erneut senden (neuer Link)"}</button>}
                {o.dokumentId && <a className="btn small secondary" href={`/api/vertrieb/angebote/${o.id}/pdf`}>PDF</a>}
                {o.unterschriftDokumentId && <a className="btn small secondary" href={`/api/vertrieb/angebote/${o.id}/pdf?unterschrieben=true`}>Unterschriebenes PDF</a>}
                {(o.status === "ENTWURF" || o.status === "VERSENDET") && <button className="btn small plain" onClick={() => act(() => api(`/vertrieb/angebote/${o.id}/zurueckziehen`, { method: "POST" }))}>Zurückziehen</button>}
              </div>
              {o.status === "VERSENDET" && (
                <form className="row" onSubmit={(e) => {
                  e.preventDefault();
                  const fd = new FormData(); fd.set("unterzeichner", off.name); if (off.file) fd.set("datei", off.file);
                  void act(() => api(`/vertrieb/angebote/${o.id}/offline-annahme`, { method: "POST", body: fd }));
                }}>
                  <strong className="small">Offline-Annahme:</strong>
                  <input style={{ maxWidth: 220 }} placeholder="Unterzeichner" aria-label="Unterzeichner" required value={off.name} onChange={(e) => setOffline({ ...offline, [o.id]: { ...off, name: e.target.value } })} />
                  <input type="file" accept="application/pdf" aria-label="Unterschriebenes Angebot (PDF)" required style={{ maxWidth: 260 }} onChange={(e) => setOffline({ ...offline, [o.id]: { ...off, file: e.target.files?.[0] ?? null } })} />
                  <button className="btn small secondary">Hochladen und annehmen</button>
                </form>
              )}
            </article>
          );
        })}
        {!closed && <OfferForm anfrage={a} dists={dists} onCreated={load} />}
      </div>
    </>
  );
}

function OfferForm({ anfrage, dists, onCreated }: { anfrage: Inquiry; dists: { id: string; name: string }[]; onCreated: () => void }) {
  const sparte0 = anfrage.stromKwh ? "STROM" : "GAS";
  const [f, setF] = useState({
    distributionId: "", lieferant: "", sparte: sparte0, jahresverbrauchKwh: String((sparte0 === "STROM" ? anfrage.stromKwh : anfrage.gasKwh) ?? ""),
    arbeitspreisCt: "", grundpreisEurMonat: "", laufzeitMonate: "24", preisgarantieBis: "", gueltigBis: inDays(14), bemerkung: "", provisionEur: "",
  });
  const [error, setError] = useState<unknown>(null);
  const set = (k: keyof typeof f) => (e: React.ChangeEvent<HTMLInputElement>) => setF({ ...f, [k]: e.target.value });
  const n = (v: string) => (v.trim() === "" ? null : Number(v.replace(",", ".")));
  useEffect(() => { if (!f.distributionId && dists[0]) setF((x) => ({ ...x, distributionId: dists[0].id })); }, [dists, f.distributionId]);

  async function submit(e: React.FormEvent) {
    e.preventDefault(); setError(null);
    try {
      await api(`/vertrieb/anfragen/${anfrage.id}/angebote`, { method: "POST", json: {
        ...f, jahresverbrauchKwh: n(f.jahresverbrauchKwh), arbeitspreisCt: n(f.arbeitspreisCt), grundpreisEurMonat: n(f.grundpreisEurMonat),
        laufzeitMonate: n(f.laufzeitMonate), preisgarantieBis: f.preisgarantieBis || null, bemerkung: f.bemerkung || null, provisionEur: n(f.provisionEur),
      } });
      onCreated();
    } catch (err) { setError(err); }
  }

  return (
    <form className="card stack" onSubmit={submit}>
      <h3>Neues Angebot</h3>
      <ErrorBox error={error} />
      <div className="grid-3">
        <Select label="Distribution" required value={f.distributionId} onChange={(v) => setF({ ...f, distributionId: v })} options={dists.map((x) => [x.id, x.name])} />
        <Field label="Lieferant" required value={f.lieferant} onChange={set("lieferant")} />
        <Select label="Sparte" required value={f.sparte} onChange={(v) => setF({ ...f, sparte: v, jahresverbrauchKwh: String((v === "STROM" ? anfrage.stromKwh : anfrage.gasKwh) ?? "") })} options={[["STROM", "Strom"], ["GAS", "Gas"]]} />
        <Field label="Jahresverbrauch kWh" required inputMode="numeric" value={f.jahresverbrauchKwh} onChange={set("jahresverbrauchKwh")} />
        <Field label="Arbeitspreis ct/kWh netto" required inputMode="decimal" value={f.arbeitspreisCt} onChange={set("arbeitspreisCt")} />
        <Field label="Grundpreis €/Monat netto" required inputMode="decimal" value={f.grundpreisEurMonat} onChange={set("grundpreisEurMonat")} />
        <Field label="Laufzeit (Monate)" required type="number" min={1} max={120} value={f.laufzeitMonate} onChange={set("laufzeitMonate")} />
        <Field label="Preisgarantie bis" type="date" value={f.preisgarantieBis} onChange={set("preisgarantieBis")} />
        <Field label="Angebot gültig bis" required type="date" value={f.gueltigBis} onChange={set("gueltigBis")} />
        <Field label="Provision € (optional)" inputMode="decimal" value={f.provisionEur} onChange={set("provisionEur")} hint="Leer = Provisionsregel" />
      </div>
      <Field label="Hinweise für den Kunden" maxLength={2000} value={f.bemerkung} onChange={set("bemerkung")} />
      <button className="btn">Angebot anlegen</button>
    </form>
  );
}
