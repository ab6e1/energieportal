import type { ConsentTyp, OrderView } from "@/lib/api";

// Wortlaut der Erklärungen; identisch im Online-Abschluss und auf dem Papierformular.
export const CONSENT_TEXT: Partial<Record<ConsentTyp, string>> = {
  AGB: "Ich akzeptiere die Allgemeinen Geschäftsbedingungen des Lieferanten.",
  DATENSCHUTZ: "Ich habe die Datenschutzhinweise zur Kenntnis genommen, einschließlich der Weitergabe meiner Daten an den Lieferanten.",
  WIDERRUFSBELEHRUNG: "Ich habe die Widerrufsbelehrung gelesen.",
  KUENDIGUNGSVOLLMACHT: "Ich bevollmächtige den Lieferanten, meinen bisherigen Liefervertrag zu kündigen und den Wechsel durchzuführen.",
  SEPA_MANDAT: "Ich erteile dem Lieferanten ein SEPA-Lastschriftmandat für die vereinbarten Zahlungen. Die Mandatsreferenz und die Gläubiger-ID teilt der Lieferant vor der ersten Belastung mit.",
  VORZEITIGE_BELIEFERUNG: "Ich verlange ausdrücklich, dass die Belieferung vor Ablauf der Widerrufsfrist beginnt. Mir ist bekannt, dass ich bei einem Widerruf Wertersatz für die bis dahin gelieferte Energie leisten muss (§ 357a Abs. 2 BGB).",
  WERBUNG_EMAIL: "Ich möchte Angebote und Informationen per E-Mail erhalten (jederzeit widerruflich).",
  WERBUNG_TELEFON: "Ich möchte Angebote und Informationen per Telefon erhalten (jederzeit widerruflich).",
};

/** Pflichterklärungen je Auftrag (spiegelt OrderService.requiredConsents im Backend). */
export function requiredConsents(o: Pick<OrderView, "wechselart" | "zahlungsart">): ConsentTyp[] {
  return ["AGB", "DATENSCHUTZ", "WIDERRUFSBELEHRUNG",
    ...(o.wechselart === "LIEFERANTENWECHSEL" ? ["KUENDIGUNGSVOLLMACHT" as const] : []),
    ...(o.zahlungsart === "LASTSCHRIFT" ? ["SEPA_MANDAT" as const] : [])];
}
export const OPTIONAL_CONSENTS: ConsentTyp[] = ["VORZEITIGE_BELIEFERUNG", "WERBUNG_EMAIL", "WERBUNG_TELEFON"];
