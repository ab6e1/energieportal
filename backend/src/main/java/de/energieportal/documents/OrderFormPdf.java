package de.energieportal.documents;

import de.energieportal.catalog.TariffView;
import de.energieportal.ordering.Enums.Wechselart;
import de.energieportal.ordering.Enums.Zahlungsart;
import de.energieportal.ordering.Order;
import de.energieportal.ordering.Validators;
import org.openpdf.text.*;
import org.openpdf.text.pdf.PdfWriter;

import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import static de.energieportal.documents.OrderConfirmationPdf.*;

/**
 * Vorausgefülltes Auftragsformular zum Ausdrucken und Unterschreiben (Abschluss außerhalb von Geschäftsräumen,
 * § 312b BGB). Enthält die Vertragszusammenfassung (§ 41 Abs. 4 EnWG), Ankreuzfelder für die Erklärungen
 * (nicht vorausgefüllt) und die Hinweise zum Widerrufsrecht. Der Kunde erhält eine Ausfertigung (§ 312f Abs. 1 BGB).
 */
final class OrderFormPdf {
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.of("Europe/Berlin"));
    private OrderFormPdf() {}

    static byte[] render(Order o, TariffView t, String vermittler, String revokeUrl) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        org.openpdf.text.Document doc = new org.openpdf.text.Document(PageSize.A4, 56, 56, 48, 48);
        PdfWriter.getInstance(doc, out);
        doc.addTitle("Auftragsformular " + t.tarifname());
        doc.open();
        doc.add(new Paragraph("Auftrag zur Belieferung mit " + ("STROM".equals(t.sparte().name()) ? "Strom" : "Erdgas"), H1));
        doc.add(new Paragraph("Formular-Nr. " + o.getId().toString().substring(0, 8).toUpperCase() + " · erstellt " + DT.format(Instant.now())
                + " · vermittelt durch " + vermittler, N));

        section(doc, "Vertragszusammenfassung", new String[][]{
                {"Lieferant (Vertragspartner)", t.lieferantName() + ", " + t.lieferantAnschrift()},
                {"Kontakt Lieferant", t.lieferantKontakt()},
                {"Tarif", t.tarifname() + " (Version " + t.version() + ")"},
                {"Arbeitspreis (brutto)", num(t.arbeitspreisCtKwh()) + " ct/kWh"},
                {"Grundpreis (brutto)", eur(t.grundpreisEurMonat()) + " pro Monat"},
                {"Jahresverbrauch (Prognose)", o.getJahresverbrauchKwh() + " kWh"},
                {"Voraussichtliche Jahreskosten", t.preis() == null ? "" : eur(t.preis().jahreskostenEur())},
                {"Mindestlaufzeit / Verlängerung", t.laufzeitMonate() + " Monate / " + t.verlaengerung()},
                {"Kündigungsfrist", t.kuendigungsfrist()},
                {"Preisgarantie", t.preisgarantie()},
                {"Streitbeilegung", t.schlichtungsstelle()},
        });
        section(doc, "Vertragspartner und Lieferstelle", new String[][]{
                {"Name", join(o.getAnrede(), o.getTitel(), o.getVorname(), o.getNachname())},
                {"Geburtsdatum", o.getGeburtsdatum() == null ? "" : d(o.getGeburtsdatum())},
                {"Lieferanschrift", o.getStrasse() + " " + o.getHausnummer() + ", " + o.getPlz() + " " + o.getOrt()},
                {"E-Mail / Telefon", nz(o.getEmail()) + " / " + nz(o.getTelefonMobil() != null ? o.getTelefonMobil() : o.getTelefonFestnetz())},
                {"Zählernummer / MaLo-ID", nz(o.getZaehlernummer()) + " / " + nz(o.getMaloId())},
                {"Belieferung", o.getWechselart() == Wechselart.LIEFERANTENWECHSEL ? "Lieferantenwechsel zum " + (o.getWunschtermin() == null ? "nächstmöglichen Termin" : d(o.getWunschtermin()))
                        + ", bisheriger Lieferant: " + nz(o.getVorversorger()) : o.getWechselart() == Wechselart.EINZUG ? "Neueinzug" : "schnellstmöglich"},
                {"Zahlungsweise", o.getZahlungsart() == Zahlungsart.LASTSCHRIFT ? "SEPA-Lastschrift, Kontoinhaber " + nz(o.getKontoinhaber()) + ", IBAN " + Validators.maskIban(o.getIban()) : "Überweisung"},
        });

        doc.add(spacer());
        doc.add(new Paragraph("Erklärungen (bitte selbst ankreuzen)", H2));
        box(doc, "Ich habe die AGB des Lieferanten, die Datenschutzhinweise und die Widerrufsbelehrung erhalten und akzeptiere die AGB. (erforderlich)");
        if (o.getWechselart() == Wechselart.LIEFERANTENWECHSEL)
            box(doc, "Ich bevollmächtige den Lieferanten, meinen bisherigen Liefervertrag zu kündigen. (erforderlich für den Wechsel)");
        if (o.getZahlungsart() == Zahlungsart.LASTSCHRIFT)
            box(doc, "SEPA-Lastschriftmandat: Ich ermächtige den Lieferanten, Zahlungen von meinem Konto mittels Lastschrift einzuziehen. (erforderlich bei Lastschrift)");
        box(doc, "Ich verlange ausdrücklich, dass die Belieferung vor Ablauf der Widerrufsfrist beginnt. Bei Widerruf schulde ich Wertersatz für die bis dahin erfolgte Lieferung (§ 357a Abs. 2 BGB). (freiwillig)");
        box(doc, "Ich wünsche die Rechnung per Post. (freiwillig)");
        box(doc, "Ich willige ein, Angebote per E-Mail zu erhalten; Widerruf jederzeit möglich. (freiwillig)");
        box(doc, "Ich willige ein, Angebote per Telefon zu erhalten; Widerruf jederzeit möglich. (freiwillig)");

        doc.add(spacer());
        doc.add(new Paragraph("Widerrufsrecht", H2));
        doc.add(new Paragraph("Sie haben das Recht, binnen vierzehn Tagen ohne Angabe von Gründen diesen Vertrag zu widerrufen. "
                + "Maßgeblich ist die beigefügte Widerrufsbelehrung des Lieferanten mit Muster-Widerrufsformular. "
                + "Der Widerruf ist auch online möglich: " + revokeUrl, N));
        doc.add(spacer());
        doc.add(new Paragraph("\n\n________________________________          ________________________________\n"
                + "Ort, Datum                                                       Unterschrift " + join(o.getVorname(), o.getNachname()), N));
        doc.add(spacer());
        doc.add(new Paragraph("Original an den Vermittler, Ausfertigung verbleibt beim Kunden. Nach Erfassung erhält der Kunde "
                + "zusätzlich eine Bestätigung mit Vertragszusammenfassung per E-Mail. Vertragspartner ist ausschließlich der genannte Lieferant.", S));
        doc.close();
        return out.toByteArray();
    }

    private static void box(org.openpdf.text.Document doc, String text) {
        Paragraph p = new Paragraph("[   ]  " + text, N);
        p.setSpacingBefore(3);
        doc.add(p);
    }
}
