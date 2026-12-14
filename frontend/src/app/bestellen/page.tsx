"use client";
import { Suspense, useEffect, useMemo, useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import {
  api, ApiError, date, eur, type ConsentTyp, type OrderData, type OrderSummary, type OrderView, type TariffView,
} from "@/lib/api";
import { useSession } from "@/lib/session";
import { TariffDetails } from "@/components/TariffDetails";
import { ErrorBox, Field, Select } from "@/components/ui";

// Schritte in der Gruppierung des Partnerportal-Formulars (Architektur: Feldzuordnung).
const STEPS = ["Vertragspartner", "Kontakt", "Bankverbindung", "Lieferbeginn", "Prüfen & bestellen"];

export default function Page() { return <Suspense><Checkout /></Suspense>; }

function Checkout() {
  const sp = useSearchParams();
  const router = useRouter();
  const { user } = useSession();
  const [step, setStep] = useState(0);
  const [orderId, setOrderId] = useState<string | null>(sp.get("auftrag"));
  const [d, setD] = useState<OrderData>({
    tariffId: sp.get("tarif") ?? "", jahresverbrauchKwh: Number(sp.get("kwh") ?? 0) || 0,
    plz: sp.get("plz") ?? "", land: "DE", zahlungsart: "LASTSCHRIFT", wechselart: "LIEFERANTENWECHSEL", rechnungPerPost: false,
  });
  const [tariff, setTariff] = useState<TariffView | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (user === null) router.replace(`/anmelden?next=${encodeURIComponent(location.pathname + location.search)}`);
  }, [user, router]);

  // Bestehenden Entwurf laden
  useEffect(() => {
    if (!user || !orderId || d.vorname !== undefined) return;
    api<OrderView>(`/orders/${orderId}`).then((o) => {
      const keys: (keyof OrderData)[] = ["tariffId", "jahresverbrauchKwh", "anrede", "titel", "vorname", "nachname", "firma",
        "geburtsdatum", "land", "plz", "ort", "strasse", "hausnummer", "telefonFestnetz", "telefonMobil", "fax", "email",
        "zahlungsart", "kontoinhaber", "bic", "rechnungsadresseAbweichend", "wechselart", "wunschtermin", "zaehlernummer",
        "maloId", "meloId", "messstellenbetreiber", "vorversorger", "vorversorgerKundennr", "altvertragGekuendigtZum", "rechnungPerPost"];
      const src = o as unknown as Record<string, unknown>;
      setD(Object.fromEntries(keys.map((k) => [k, src[k] ?? undefined])) as unknown as OrderData);
    }).catch(setError);
  }, [user, orderId]); // eslint-disable-line react-hooks/exhaustive-deps

  useEffect(() => {
    if (d.tariffId) api<TariffView>(`/tariffs/${d.tariffId}${d.jahresverbrauchKwh ? `?verbrauchKwh=${d.jahresverbrauchKwh}` : ""}`).then(setTariff).catch(setError);
  }, [d.tariffId, d.jahresverbrauchKwh]);

  const set = <K extends keyof OrderData>(k: K) => (v: OrderData[K]) => setD((x) => ({ ...x, [k]: v }));
  const inp = (k: keyof OrderData) => ({
    value: (d[k] as string | number | undefined) ?? "",
    onChange: (e: React.ChangeEvent<HTMLInputElement>) => set(k)(e.target.value as never),
  });

  /** Speichert den Stand als Entwurf ("parken"), damit nichts verloren geht. */
  async function save(nextStep: number) {
    setBusy(true); setError(null);
    try {
      const body = { ...d, iban: d.iban || undefined };
      const o = orderId
        ? await api<OrderView>(`/orders/${orderId}`, { method: "PUT", json: body })
        : await api<OrderView>("/orders", { method: "POST", json: body });
      setOrderId(o.id);
      if (!orderId) history.replaceState(null, "", `/bestellen?auftrag=${o.id}`);
      setStep(nextStep);
      window.scrollTo({ top: 0 });
    } catch (err) { setError(err); } finally { setBusy(false); }
  }

  if (!user) return <p className="muted">Lädt …</p>;
  if (!d.tariffId && !orderId) return <div className="alert warn">Bitte zuerst einen Tarif auswählen.</div>;

  return (
    <>
      <h1>Vertrag abschließen</h1>
      {tariff && <p className="lead">{tariff.tarifname} · {tariff.lieferantName}{tariff.preis && ` · voraussichtlich ${eur(tariff.preis.abschlagEurMonat)}/Monat`}</p>}
      <ol className="steps" aria-label="Fortschritt">
        {STEPS.map((s, i) => <li key={s} aria-current={i === step ? "step" : undefined} className={i < step ? "done" : ""}>{i + 1}. {s}</li>)}
      </ol>
      <ErrorBox error={error} />

      <form className="card stack" onSubmit={(e) => { e.preventDefault(); void save(step + 1); }} style={{ display: step < 4 ? undefined : "none" }}>
        {step === 0 && <>
          <h2 style={{ marginTop: 0 }}>Lieferadresse und Vertragspartner</h2>
          <div className="grid-3">
            <Select label="Anrede" required value={d.anrede} onChange={set("anrede")} options={[["Frau", "Frau"], ["Herr", "Herr"], ["Divers", "Divers"]]} />
            <Field label="Titel" {...inp("titel")} />
            <Field label="Geburtsdatum" type="date" required {...inp("geburtsdatum")} hint="Vertragspartner müssen volljährig sein." />
          </div>
          <div className="grid-2">
            <Field label="Vorname" required autoComplete="given-name" {...inp("vorname")} />
            <Field label="Nachname" required autoComplete="family-name" {...inp("nachname")} />
          </div>
          <div className="grid-3">
            <Field label="Straße" required autoComplete="address-line1" {...inp("strasse")} />
            <Field label="Hausnummer" required {...inp("hausnummer")} />
            <Field label="Postleitzahl" required inputMode="numeric" maxLength={5} autoComplete="postal-code" {...inp("plz")} />
          </div>
          <Field label="Ort" required autoComplete="address-level2" {...inp("ort")} />
          <Field label="Jahresverbrauch (kWh)" type="number" min={1} required value={d.jahresverbrauchKwh || ""}
            onChange={(e) => set("jahresverbrauchKwh")(Number(e.target.value))} />
        </>}

        {step === 1 && <>
          <h2 style={{ marginTop: 0 }}>Kontaktdaten</h2>
          <Field label="E-Mail" type="email" required autoComplete="email" {...inp("email")} hint="An diese Adresse senden wir die Vertragsbestätigung." />
          <div className="grid-3">
            <Field label="Mobil" type="tel" autoComplete="tel" {...inp("telefonMobil")} />
            <Field label="Festnetz" type="tel" {...inp("telefonFestnetz")} />
            <Field label="Fax" type="tel" {...inp("fax")} />
          </div>
        </>}

        {step === 2 && <>
          <h2 style={{ marginTop: 0 }}>Zahlungsweise</h2>
          <p className="muted small">Die Zahlung erfolgt direkt an den Lieferanten. Wir ziehen keine Beträge ein.</p>
          <Select label="Zahlungsweise" required value={d.zahlungsart} onChange={(v) => set("zahlungsart")(v as OrderData["zahlungsart"])}
            options={[["LASTSCHRIFT", "SEPA-Lastschrift"], ["UEBERWEISUNG", "Überweisung (Selbstzahler)"]]} />
          {d.zahlungsart === "LASTSCHRIFT" && <>
            <Field label="Kontoinhaber" required {...inp("kontoinhaber")} />
            <Field label="IBAN" required autoComplete="off" spellCheck={false} {...inp("iban")}
              hint={orderId && !d.iban ? "Aus Sicherheitsgründen bitte erneut eingeben." : "Wird verschlüsselt gespeichert."} />
          </>}
          <label className="field"><span>Abweichende Rechnungsadresse (optional)</span>
            <textarea rows={2} value={d.rechnungsadresseAbweichend ?? ""} onChange={(e) => set("rechnungsadresseAbweichend")(e.target.value)} /></label>
        </>}

        {step === 3 && <>
          <h2 style={{ marginTop: 0 }}>Lieferbeginn und bisheriger Versorger</h2>
          <Select label="Anlass" required value={d.wechselart} onChange={(v) => set("wechselart")(v as OrderData["wechselart"])}
            options={[["LIEFERANTENWECHSEL", "Lieferantenwechsel zum Wunschtermin"], ["SCHNELLSTMOEGLICH", "Schnellstmöglich wechseln"],
              ["EINZUG", tariff?.neueinzugErlaubt === false ? "Einzug (in diesem Tarif nicht möglich)" : "Einzug / Neubezug"]]} />
          {d.wechselart === "EINZUG" && tariff?.neueinzugErlaubt === false &&
            <div className="alert warn">Dieser Tarif ist für Neueinzüge nicht verfügbar. Bitte einen anderen Tarif wählen.</div>}
          <div className="grid-2">
            <Field label="Gewünschter Lieferbeginn" type="date" required={d.wechselart === "LIEFERANTENWECHSEL"} {...inp("wunschtermin")} />
            <Field label="Altvertrag bereits gekündigt zum (optional)" type="date" {...inp("altvertragGekuendigtZum")} />
          </div>
          <div className="grid-2">
            <Field label="Zählernummer" {...inp("zaehlernummer")} hint="Zählernummer oder Marktlokations-ID ist erforderlich." />
            <Field label="Marktlokations-ID (MaLo-ID)" inputMode="numeric" maxLength={11} {...inp("maloId")} hint="11 Ziffern, steht auf der Jahresabrechnung." />
          </div>
          <div className="grid-2">
            <Field label="Bisheriger Lieferant" required={d.wechselart === "LIEFERANTENWECHSEL"} {...inp("vorversorger")} />
            <Field label="Bisherige Kundennummer" {...inp("vorversorgerKundennr")} />
          </div>
          <div className="grid-2">
            <Field label="Messlokations-ID (optional)" {...inp("meloId")} />
            <Field label="Abweichender Messstellenbetreiber (optional)" {...inp("messstellenbetreiber")} />
          </div>
          <label className="check"><input type="checkbox" checked={!!d.rechnungPerPost} onChange={(e) => set("rechnungPerPost")(e.target.checked)} />
            <span>Rechnung zusätzlich per Post erhalten</span></label>
        </>}

        <div className="row" style={{ justifyContent: "space-between" }}>
          <button type="button" className="btn plain" disabled={step === 0} onClick={() => setStep(step - 1)}>Zurück</button>
          <button className="btn" disabled={busy}>{busy ? "Speichert …" : "Weiter"}</button>
        </div>
      </form>

      {step === 4 && orderId && <Review orderId={orderId} onBack={() => setStep(3)} />}
    </>
  );
}

const CONSENT_TEXT: Partial<Record<ConsentTyp, string>> = {
  AGB: "Ich akzeptiere die Allgemeinen Geschäftsbedingungen des Lieferanten.",
  DATENSCHUTZ: "Ich habe die Datenschutzhinweise zur Kenntnis genommen, einschließlich der Weitergabe meiner Daten an den Lieferanten.",
  WIDERRUFSBELEHRUNG: "Ich habe die Widerrufsbelehrung gelesen.",
  KUENDIGUNGSVOLLMACHT: "Ich bevollmächtige den Lieferanten, meinen bisherigen Liefervertrag zu kündigen und den Wechsel durchzuführen.",
  SEPA_MANDAT: "Ich erteile dem Lieferanten ein SEPA-Lastschriftmandat für die vereinbarten Zahlungen. Die Mandatsreferenz und die Gläubiger-ID teilt der Lieferant vor der ersten Belastung mit.",
  VORZEITIGE_BELIEFERUNG: "Ich verlange ausdrücklich, dass die Belieferung vor Ablauf der Widerrufsfrist beginnt. Mir ist bekannt, dass ich bei einem Widerruf Wertersatz für die bis dahin gelieferte Energie leisten muss (§ 357a Abs. 2 BGB).",
  WERBUNG_EMAIL: "Ich möchte Angebote und Informationen per E-Mail erhalten (jederzeit widerruflich).",
  WERBUNG_TELEFON: "Ich möchte Angebote und Informationen per Telefon erhalten (jederzeit widerruflich).",
};

function Review({ orderId, onBack }: { orderId: string; onBack: () => void }) {
  const router = useRouter();
  const [s, setS] = useState<OrderSummary | null>(null);
  const [error, setError] = useState<unknown>(null);
  const [c, setC] = useState<Partial<Record<ConsentTyp, boolean>>>({}); // nichts vorausgewählt (R3)
  const [name, setName] = useState("");
  const [busy, setBusy] = useState(false);
  const idemKey = useMemo(() => crypto.randomUUID(), []);

  useEffect(() => { api<OrderSummary>(`/orders/${orderId}/summary`).then(setS).catch(setError); }, [orderId]);
  if (!s) return error ? <ErrorBox error={error} /> : <p className="muted">Lädt …</p>;
  const o = s.auftrag;
  const required: ConsentTyp[] = ["AGB", "DATENSCHUTZ", "WIDERRUFSBELEHRUNG",
    ...(o.wechselart === "LIEFERANTENWECHSEL" ? ["KUENDIGUNGSVOLLMACHT" as const] : []),
    ...(o.zahlungsart === "LASTSCHRIFT" ? ["SEPA_MANDAT" as const] : [])];
  const optional: ConsentTyp[] = ["VORZEITIGE_BELIEFERUNG", "WERBUNG_EMAIL", "WERBUNG_TELEFON"];
  const ready = s.fehlendeAngaben.length === 0 && required.every((r) => c[r]) && name.trim().length > 3;

  async function order() {
    setBusy(true); setError(null);
    try {
      await api(`/orders/${orderId}/submit`, { method: "POST", headers: { "Idempotency-Key": idemKey }, json: { einwilligungen: c, unterschriftName: name } });
      router.push(`/konto?bestellt=${orderId}`);
    } catch (err) { setError(err); if (err instanceof ApiError && err.status === 409) onBack(); } finally { setBusy(false); }
  }

  const box = (t: ConsentTyp, req: boolean) => (
    <label key={t} className="check">
      <input type="checkbox" checked={!!c[t]} onChange={(e) => setC({ ...c, [t]: e.target.checked })} aria-required={req} />
      <span>{CONSENT_TEXT[t]}{req && <span className="muted"> (erforderlich)</span>}</span>
    </label>
  );

  return (
    <div className="stack">
      {s.fehlendeAngaben.length > 0 && (
        <div className="alert err" role="alert"><strong>Bitte noch ergänzen:</strong>
          <ul>{s.fehlendeAngaben.map((f) => <li key={f}>{f}</li>)}</ul>
          <button className="btn small secondary" onClick={onBack} style={{ marginTop: 10 }}>Angaben bearbeiten</button>
        </div>
      )}
      {/* R2 / § 312j BGB: wesentliche Informationen unmittelbar vor dem Bestellbutton */}
      <section aria-labelledby="zus"><h2 id="zus">Zusammenfassung</h2>
        <div className="group">
          <div className="item"><span>Vertragspartner</span><span>{o.anrede} {o.titel} {o.vorname} {o.nachname}</span></div>
          <div className="item"><span>Lieferadresse</span><span>{o.strasse} {o.hausnummer}, {o.plz} {o.ort}</span></div>
          <div className="item"><span>E-Mail</span><span>{o.email}</span></div>
          <div className="item"><span>Zahlung</span><span>{o.zahlungsart === "LASTSCHRIFT" ? `SEPA-Lastschrift ${o.ibanMaskiert ?? ""}` : "Überweisung"}</span></div>
          <div className="item"><span>Lieferbeginn</span><span>{o.wechselart === "SCHNELLSTMOEGLICH" ? "schnellstmöglich" : date(o.wunschtermin)}</span></div>
          <div className="item"><span>Zähler / MaLo-ID</span><span>{o.zaehlernummer || "–"} / {o.maloId || "–"}</span></div>
        </div>
        <TariffDetails t={s.tarif} />
      </section>

      <section className="card" aria-labelledby="wb">
        <h3 id="wb">Widerrufsbelehrung</h3>
        <p className="small">Sie können Ihre Vertragserklärung innerhalb von 14 Tagen ohne Angabe von Gründen widerrufen. Die Frist beginnt mit Vertragsschluss.</p>
        <p className="small muted">Platzhalter: Der vollständige, rechtsverbindliche Wortlaut (Stand {s.textVersionen.WIDERRUFSBELEHRUNG}) und das Muster-Widerrufsformular werden vom Lieferanten bereitgestellt und vor dem Livegang hier eingebunden.</p>
      </section>

      <section className="card" aria-labelledby="ew">
        <h3 id="ew">Erklärungen</h3>
        {required.map((t) => box(t, true))}
        <hr style={{ border: 0, borderTop: "1px solid var(--sep)" }} />
        {optional.map((t) => box(t, false))}
        <Field label="Unterschrift: vollständiger Name" required value={name} onChange={(e) => setName(e.target.value)}
          hint={`Bitte genau „${o.vorname} ${o.nachname}“ eingeben. Ihre Erklärung wird mit Zeitstempel protokolliert.`} />
      </section>

      <ErrorBox error={error} />
      <div className="row" style={{ justifyContent: "space-between" }}>
        <button className="btn plain" onClick={onBack}>Zurück</button>
        <button className="btn" disabled={!ready || busy} onClick={order}>{busy ? "Wird übermittelt …" : "Zahlungspflichtig bestellen"}</button>
      </div>
    </div>
  );
}
