// Typisierte Service-Schicht für die REST-API des Backends.

export type Role = "PRIVATKUNDE" | "GEWERBEKUNDE" | "VERTRIEB" | "BACKOFFICE" | "ADMIN";
export interface CurrentUser { id: string; email: string; vorname: string; nachname: string; roles: Role[]; staff: boolean }

export type Sparte = "STROM" | "GAS";
export interface PriceQuote { jahresverbrauchKwh: number; arbeitskostenEur: number; grundkostenEur: number; jahreskostenEur: number; abschlagEurMonat: number }
export interface TariffView {
  id: string; tarifKey: string; version: number; distributionName: string; kundengruppe: string; sparte: Sparte;
  tarifname: string; lieferantName: string; lieferantAnschrift: string; lieferantRegistergericht: string;
  lieferantRegisterNr: string; lieferantKontakt: string; arbeitspreisCtKwh: number; grundpreisEurMonat: number;
  laufzeitMonate: number; verlaengerung: string; kuendigungsfrist: string; preisgarantie: string; preisanpassung: string;
  bonus: string | null; zahlungsweisen: string; haftung: string; schlichtungsstelle: string; wechselHinweis: string;
  neueinzugErlaubt: boolean; agbVersion: string; gueltigAb: string; gueltigBis: string | null; preis: PriceQuote | null;
}

export type Zahlungsart = "LASTSCHRIFT" | "UEBERWEISUNG";
export type Wechselart = "LIEFERANTENWECHSEL" | "SCHNELLSTMOEGLICH" | "EINZUG";
export type OrderStatus = "ENTWURF" | "EINGEREICHT" | "UEBERGEBEN" | "ANGENOMMEN" | "ABGELEHNT" | "WIDERRUFEN" | "GEKUENDIGT";
export type ConsentTyp = "AGB" | "DATENSCHUTZ" | "WIDERRUFSBELEHRUNG" | "VORZEITIGE_BELIEFERUNG" | "KUENDIGUNGSVOLLMACHT"
  | "SEPA_MANDAT" | "RECHNUNG_POST" | "WERBUNG_EMAIL" | "WERBUNG_TELEFON";

export interface OrderData {
  tariffId: string; jahresverbrauchKwh: number;
  anrede?: string; titel?: string; vorname?: string; nachname?: string; firma?: string; geburtsdatum?: string;
  land?: string; plz?: string; ort?: string; strasse?: string; hausnummer?: string;
  telefonFestnetz?: string; telefonMobil?: string; fax?: string; email?: string;
  zahlungsart?: Zahlungsart; kontoinhaber?: string; iban?: string; bic?: string; rechnungsadresseAbweichend?: string;
  wechselart?: Wechselart; wunschtermin?: string; zaehlernummer?: string; maloId?: string; meloId?: string;
  messstellenbetreiber?: string; vorversorger?: string; vorversorgerKundennr?: string; altvertragGekuendigtZum?: string;
  rechnungPerPost?: boolean;
}

export interface OrderView extends Omit<OrderData, "iban"> {
  id: string; status: OrderStatus; tariffVersion: number; sparte: Sparte; jahreskostenEur: number | null;
  abschlagEur: number | null; ibanMaskiert: string | null; unterschriftName: string | null; eingereichtAm: string | null;
  portalAuftragsnummer: string | null; createdAt: string;
  vertragskennung: string | null; entschiedenAm: string | null; widerrufBis: string | null; widerrufbar: boolean;
  signaturweg: "ONLINE" | "OFFLINE" | null; erfasstDurchVertrieb: boolean; unterschriftDokumentId: string | null;
}
export interface AssistedDetail { auftrag: OrderView; fehlendeAngaben: string[] }

export interface Receipt { id: string; typ: "WIDERRUF" | "KUENDIGUNG" | "LOESCHUNG"; eingangAm: string; inhalt: string }
export interface Declaration {
  id: string; typ: "WIDERRUF" | "KUENDIGUNG" | "LOESCHUNG"; eingangAm: string; name: string; vertragskennung: string | null;
  email: string; anschrift: string | null; kuendigungsart: "ORDENTLICH" | "AUSSERORDENTLICH" | null; kuendigungZum: string | null;
  grund: string | null; auftragId: string | null; fristgerecht: boolean | null; status: "EINGEGANGEN" | "WEITERGELEITET" | "ERLEDIGT";
  weitergeleitetAm: string | null; erledigtAm: string | null; bemerkung: string | null;
}
export interface DocumentRow { id: string; typ: string; auftragId: string; dateiname: string; groesse: number; sha256: string; createdAt: string }
export interface UserRow { id: string; email: string; vorname: string; nachname: string; roles: Role[]; enabled: boolean; mfaEnabled: boolean; lockedUntil: string | null; createdAt: string }
export interface LoginResult { status: "OK" | "MFA_REQUIRED" | "MFA_SETUP_REQUIRED"; user: CurrentUser | null }

export interface OrderSummary { auftrag: OrderView; tarif: TariffView; fehlendeAngaben: string[]; textVersionen: Record<ConsentTyp, string> }

export interface Handover { id: string; auftragId: string; status: "OFFEN" | "IN_BEARBEITUNG" | "ERLEDIGT"; portalAuftragsnummer: string | null; createdAt: string; integrationsTyp: string }
export interface HandoverRow { uebergabe: Handover; auftrag: OrderView; tarifname: string }
export interface CopyHelp { uebergabe: Handover; distribution: string; tarifname: string; abschnitte: { titel: string; felder: { label: string; wert: string }[] }[] }

export interface AdminTariff { tariff: Record<string, unknown> & { id: string; status: string; version: number; tarifname: string; sparte: Sparte; erstelltVon: string }; fehlendePflichtangaben: string[] }
export interface Distribution { id: string; name: string; integrationsTyp: string }

export class ApiError extends Error {
  constructor(public status: number, message: string, public errors: string[] = []) { super(message); }
}

function csrfToken(): string | undefined {
  if (typeof document === "undefined") return undefined;
  const m = document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]+)/);
  return m ? decodeURIComponent(m[1]) : undefined;
}

async function ensureCsrf() {
  if (!csrfToken()) await fetch("/api/auth/csrf", { credentials: "same-origin" });
}

export async function api<T>(path: string, init: RequestInit & { json?: unknown } = {}): Promise<T> {
  const method = (init.method ?? "GET").toUpperCase();
  const headers = new Headers(init.headers);
  if (method !== "GET") {
    await ensureCsrf();
    const t = csrfToken();
    if (t) headers.set("X-XSRF-TOKEN", t);
  }
  let body = init.body;
  if (init.json !== undefined) { headers.set("Content-Type", "application/json"); body = JSON.stringify(init.json); }
  const res = await fetch(`/api${path}`, { ...init, method, headers, body, credentials: "same-origin" });
  if (res.status === 204) return undefined as T;
  const text = await res.text();
  const data = text ? JSON.parse(text) : undefined;
  if (!res.ok) throw new ApiError(res.status, data?.message ?? `Fehler ${res.status}`, data?.errors ?? []);
  return data as T;
}

export const eur = (v: number | null | undefined) =>
  v == null ? "–" : new Intl.NumberFormat("de-DE", { style: "currency", currency: "EUR" }).format(v);
export const ct = (v: number) => `${new Intl.NumberFormat("de-DE", { maximumFractionDigits: 2 }).format(v)} ct/kWh`;
export const date = (iso?: string | null) => (iso ? new Date(iso).toLocaleDateString("de-DE") : "–");
export const dateTime = (iso?: string | null) => (iso ? new Date(iso).toLocaleString("de-DE") : "–");

export const statusLabel: Record<OrderStatus, string> = {
  ENTWURF: "Entwurf", EINGEREICHT: "Eingereicht", UEBERGEBEN: "An Lieferanten übergeben",
  ANGENOMMEN: "Angenommen", ABGELEHNT: "Abgelehnt", WIDERRUFEN: "Widerrufen", GEKUENDIGT: "Gekündigt",
};

// ---------- Inkrement 3: Gewerbe, Termine, Provisionen ----------

export type InquiryStatus = "NEU" | "IN_BEARBEITUNG" | "ANGEBOT_VERSENDET" | "GEWONNEN" | "VERLOREN";
export interface Inquiry {
  id: string; firma: string; ansprechpartner: string; email: string; telefon: string | null; plz: string; ort: string | null;
  stromKwh: number | null; gasKwh: number | null; abnahmestellen: number; nachricht: string | null; status: InquiryStatus;
  zugewiesenUserId: string | null; eingangAm: string; updatedAt: string;
}
export type OfferStatus = "ENTWURF" | "VERSENDET" | "ANGENOMMEN" | "ABGELEHNT" | "ZURUECKGEZOGEN";
export interface Offer {
  id: string; anfrageId: string; nummer: string; distributionId: string; lieferant: string; sparte: Sparte;
  jahresverbrauchKwh: number; arbeitspreisCt: number; grundpreisEurMonat: number; laufzeitMonate: number;
  preisgarantieBis: string | null; gueltigBis: string; bemerkung: string | null; provisionEur: number | null;
  status: OfferStatus; createdAt: string; versendetAm: string | null; entschiedenAm: string | null;
  annahmeWeg: "ONLINE" | "OFFLINE" | null; annahmeName: string | null; dokumentId: string | null;
  unterschriftDokumentId: string | null; jahreskostenNettoEur: number; expired: boolean;
}
export interface PublicOffer { angebot: Offer; firma: string; ansprechpartner: string; abgelaufen: boolean }

export interface Participant { id: string; name: string; email: string; userId: string | null; moderator: boolean; extern: boolean }
export interface Meeting {
  id: string; titel: string; beschreibung: string | null; typ: "KUNDENTERMIN" | "TEAMMEETING"; beginn: string; ende: string;
  organisatorUserId: string; anfrageId: string | null; status: "GEPLANT" | "ABGESAGT"; teilnehmer: Participant[];
}
export interface PublicMeeting { titel: string; beschreibung: string | null; beginn: string; ende: string; name: string; status: "GEPLANT" | "ABGESAGT" }
export interface Join { url: string; gueltigAb: string; gueltigBis: string }

export interface Commission {
  id: string; quelle: "AUFTRAG" | "ANGEBOT"; kennung: string; sparte: Sparte; kundengruppe: "PRIVAT" | "GEWERBE";
  jahresverbrauchKwh: number; betragEur: number; status: "ERWARTET" | "ABGERECHNET" | "STORNIERT"; rueckforderung: boolean;
  entstandenAm: string; abgerechnetAm: string | null; abrechnungRef: string | null;
}
export interface CommissionOverview {
  von: string; bis: string;
  summe: { erwartet: number; abgerechnet: number; storniert: number; rueckforderungen: number; anzahl: number };
  monate: { monat: string; betrag: number; anzahl: number }[];
  positionen: { provision: Commission; vermittler: string; distribution: string; ohneRegel: boolean }[];
}
export interface CommissionRule { id: string; distributionId: string; sparte: Sparte; kundengruppe: "PRIVAT" | "GEWERBE"; fixEur: number; proMwhEur: number; gueltigAb: string }

export const inquiryStatusLabel: Record<InquiryStatus, string> = {
  NEU: "Neu", IN_BEARBEITUNG: "In Bearbeitung", ANGEBOT_VERSENDET: "Angebot versendet", GEWONNEN: "Gewonnen", VERLOREN: "Verloren",
};
export const offerStatusLabel: Record<OfferStatus, string> = {
  ENTWURF: "Entwurf", VERSENDET: "Versendet", ANGENOMMEN: "Angenommen", ABGELEHNT: "Abgelehnt", ZURUECKGEZOGEN: "Zurückgezogen",
};
export const kwh = (v: number | null | undefined) => (v == null ? "–" : `${new Intl.NumberFormat("de-DE").format(v)} kWh`);
