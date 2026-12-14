import { ct, date, eur, type TariffView } from "@/lib/api";
import { Item } from "./ui";

/** Pflichtangaben nach § 41 Abs. 1 EnWG in gruppierter Darstellung. */
export function TariffDetails({ t }: { t: TariffView }) {
  return (
    <div>
      {t.preis && (<>
        <div className="group-title">Ihre Kosten bei {t.preis.jahresverbrauchKwh.toLocaleString("de-DE")} kWh</div>
        <div className="group">
          <Item k="Arbeitspreis">{ct(t.arbeitspreisCtKwh)} · {eur(t.preis.arbeitskostenEur)}/Jahr</Item>
          <Item k="Grundpreis">{eur(t.grundpreisEurMonat)}/Monat · {eur(t.preis.grundkostenEur)}/Jahr</Item>
          <Item k="Gesamtkosten pro Jahr"><strong>{eur(t.preis.jahreskostenEur)}</strong></Item>
          <Item k="Voraussichtlicher Abschlag">{eur(t.preis.abschlagEurMonat)}/Monat</Item>
        </div>
      </>)}
      <div className="group-title">Vertragsbedingungen</div>
      <div className="group">
        <Item k="Tarif">{t.tarifname} ({t.sparte === "STROM" ? "Strom" : "Gas"}, Version {t.version})</Item>
        <Item k="Laufzeit">{t.laufzeitMonate} Monate</Item>
        <Item k="Verlängerung">{t.verlaengerung}</Item>
        <Item k="Kündigung">{t.kuendigungsfrist}</Item>
        <Item k="Preisgarantie">{t.preisgarantie}</Item>
        <Item k="Preisanpassung">{t.preisanpassung}</Item>
        {t.bonus && <Item k="Bonus">{t.bonus}</Item>}
        <Item k="Zahlungsweisen">{t.zahlungsweisen.split(",").map((z) => z === "LASTSCHRIFT" ? "SEPA-Lastschrift" : z === "UEBERWEISUNG" ? "Überweisung" : z).join(", ")}</Item>
        <Item k="Neueinzug möglich">{t.neueinzugErlaubt ? "Ja" : "Nein"}</Item>
        <Item k="Gültig ab">{date(t.gueltigAb)}</Item>
      </div>
      <div className="group-title">Lieferant (Ihr Vertragspartner)</div>
      <div className="group">
        <Item k="Name">{t.lieferantName}</Item>
        <Item k="Anschrift">{t.lieferantAnschrift}</Item>
        <Item k="Register">{t.lieferantRegistergericht}, {t.lieferantRegisterNr}</Item>
        <Item k="Kontakt">{t.lieferantKontakt}</Item>
        <Item k="Haftung">{t.haftung}</Item>
        <Item k="Streitbeilegung">{t.schlichtungsstelle}</Item>
        <Item k="Lieferantenwechsel">{t.wechselHinweis}</Item>
        <Item k="AGB-Stand">{t.agbVersion}</Item>
      </div>
    </div>
  );
}
