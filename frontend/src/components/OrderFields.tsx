"use client";
import type { OrderData } from "@/lib/api";
import { Field, Select } from "@/components/ui";

/** Kompakte Erfassungsmaske für alle Auftragsfelder (Vertrieb: Telefon, Hausbesuch, Messe). */
export function OrderFields({ d, setD }: { d: OrderData; setD: (f: (x: OrderData) => OrderData) => void }) {
  const set = <K extends keyof OrderData>(k: K) => (v: OrderData[K]) => setD((x) => ({ ...x, [k]: v }));
  const inp = (k: keyof OrderData) => ({
    value: (d[k] as string | number | undefined) ?? "",
    onChange: (e: React.ChangeEvent<HTMLInputElement>) => set(k)((e.target.value || undefined) as never),
  });
  return (
    <div className="stack">
      <h3>Vertragspartner</h3>
      <div className="grid-3">
        <Select label="Anrede" required value={d.anrede} onChange={set("anrede")} options={[["Frau", "Frau"], ["Herr", "Herr"], ["Divers", "Divers"]]} />
        <Field label="Vorname" required {...inp("vorname")} />
        <Field label="Nachname" required {...inp("nachname")} />
        <Field label="Geburtsdatum" type="date" required {...inp("geburtsdatum")} />
        <Field label="Titel" {...inp("titel")} />
        <Field label="Firma (optional)" {...inp("firma")} />
        <Field label="Straße" required {...inp("strasse")} />
        <Field label="Hausnummer" required {...inp("hausnummer")} />
        <Field label="Ort" required {...inp("ort")} />
      </div>
      <h3>Kontakt</h3>
      <div className="grid-3">
        <Field label="E-Mail" type="email" required {...inp("email")} hint="Bestätigung und Kontoeinladung gehen hierhin." />
        <Field label="Mobil" type="tel" {...inp("telefonMobil")} />
        <Field label="Festnetz" type="tel" {...inp("telefonFestnetz")} />
      </div>
      <h3>Zahlung</h3>
      <div className="grid-3">
        <Select label="Zahlungsweise" required value={d.zahlungsart} onChange={(v) => set("zahlungsart")(v as OrderData["zahlungsart"])}
          options={[["LASTSCHRIFT", "SEPA-Lastschrift"], ["UEBERWEISUNG", "Überweisung"]]} />
        {d.zahlungsart === "LASTSCHRIFT" && (<>
          <Field label="Kontoinhaber" required {...inp("kontoinhaber")} />
          <Field label="IBAN" required autoComplete="off" spellCheck={false} {...inp("iban")} hint="Wird verschlüsselt gespeichert; bei Änderung neu eingeben." />
        </>)}
      </div>
      <h3>Lieferbeginn</h3>
      <div className="grid-3">
        <Select label="Anlass" required value={d.wechselart} onChange={(v) => set("wechselart")(v as OrderData["wechselart"])}
          options={[["LIEFERANTENWECHSEL", "Lieferantenwechsel"], ["SCHNELLSTMOEGLICH", "Schnellstmöglich"], ["EINZUG", "Einzug / Neubezug"]]} />
        <Field label="Wunschtermin" type="date" required={d.wechselart === "LIEFERANTENWECHSEL"} {...inp("wunschtermin")} />
        <Field label="Bisheriger Lieferant" required={d.wechselart === "LIEFERANTENWECHSEL"} {...inp("vorversorger")} />
        <Field label="Zählernummer" {...inp("zaehlernummer")} hint="Zählernummer oder MaLo-ID ist erforderlich." />
        <Field label="MaLo-ID" inputMode="numeric" maxLength={11} {...inp("maloId")} />
        <Field label="Bisherige Kundennummer" {...inp("vorversorgerKundennr")} />
      </div>
    </div>
  );
}
