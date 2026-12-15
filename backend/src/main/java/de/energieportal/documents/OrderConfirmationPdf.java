package de.energieportal.documents;

import de.energieportal.catalog.TariffView;
import de.energieportal.ordering.Consent;
import de.energieportal.ordering.Order;
import de.energieportal.ordering.Validators;
import org.openpdf.text.*;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Eingangsbestätigung der Vertragserklärung (§ 312i Abs. 1 Nr. 3 BGB) mit Vertragszusammenfassung
 * (Inhalte nach § 41 Abs. 4 EnWG) als PDF – dauerhafter Datenträger im Sinne von § 126b BGB.
 */
final class OrderConfirmationPdf {
    private static final ZoneId ZONE = ZoneId.of("Europe/Berlin");
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss 'Uhr'").withZone(ZONE);
    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    static final Font H1 = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
    static final Font H2 = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
    static final Font N = FontFactory.getFont(FontFactory.HELVETICA, 9);
    static final Font S = FontFactory.getFont(FontFactory.HELVETICA, 7.5f, Font.NORMAL, new Color(90, 90, 90));
    private static final Color LINE = new Color(210, 210, 215);

    private OrderConfirmationPdf() {}

    static byte[] render(Order o, TariffView t, List<Consent> consents, String revokeUrl, String terminateUrl) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        org.openpdf.text.Document doc = new org.openpdf.text.Document(PageSize.A4, 56, 56, 56, 56);
        PdfWriter.getInstance(doc, out);
        doc.addTitle("Auftragsbestätigung " + o.getVertragskennung());
        doc.addCreator("Energieportal");
        doc.open();

        doc.add(new Paragraph("Eingangsbestätigung Ihres Auftrags", H1));
        doc.add(new Paragraph("Vertragskennung: " + o.getVertragskennung() + "   ·   Eingang: " + DT.format(o.getEingereichtAm()), N));
        doc.add(spacer());
        doc.add(new Paragraph("Vielen Dank für Ihren Auftrag. Wir haben Ihre Vertragserklärung erhalten und leiten sie an den "
                + "Lieferanten weiter. Der Liefervertrag kommt mit der Bestätigung durch den Lieferanten zustande; über den "
                + "Lieferbeginn informiert Sie der Lieferant.", N));

        section(doc, "Vertragszusammenfassung", new String[][]{
                {"Lieferant (Vertragspartner)", t.lieferantName() + ", " + t.lieferantAnschrift()},
                {"Kontakt Lieferant", t.lieferantKontakt()},
                {"Tarif", t.tarifname() + " (" + (t.sparte().name().equals("STROM") ? "Strom" : "Gas") + ", Version " + t.version() + ")"},
                {"Arbeitspreis (brutto)", num(t.arbeitspreisCtKwh()) + " ct/kWh"},
                {"Grundpreis (brutto)", eur(t.grundpreisEurMonat()) + " pro Monat"},
                {"Jahresverbrauch (Prognose)", o.getJahresverbrauchKwh() + " kWh"},
                {"Voraussichtliche Jahreskosten", eur(o.getJahreskostenEur())},
                {"Voraussichtlicher Abschlag", eur(o.getAbschlagEur()) + " pro Monat (verbindlich legt ihn der Lieferant fest)"},
                {"Gewünschter Lieferbeginn", o.getWunschtermin() == null ? "schnellstmöglich" : d(o.getWunschtermin())},
                {"Mindestlaufzeit", t.laufzeitMonate() + " Monate"},
                {"Verlängerung", t.verlaengerung()},
                {"Kündigungsfrist", t.kuendigungsfrist()},
                {"Preisgarantie", t.preisgarantie()},
                {"Bonus", t.bonus() == null || t.bonus().isBlank() ? "keiner" : t.bonus()},
                {"Streitbeilegung", t.schlichtungsstelle()},
        });

        section(doc, "Ihre Angaben", new String[][]{
                {"Vertragspartner", join(o.getAnrede(), o.getTitel(), o.getVorname(), o.getNachname())},
                {"Geburtsdatum", o.getGeburtsdatum() == null ? "" : d(o.getGeburtsdatum())},
                {"Lieferanschrift", o.getStrasse() + " " + o.getHausnummer() + ", " + o.getPlz() + " " + o.getOrt()},
                {"E-Mail", o.getEmail()},
                {"Zahlungsweise", o.getZahlungsart() == null ? "" : o.getZahlungsart().name().equals("LASTSCHRIFT")
                        ? "SEPA-Lastschrift, IBAN " + Validators.maskIban(o.getIban()) : "Überweisung"},
                {"Zählernummer / MaLo-ID", nz(o.getZaehlernummer()) + " / " + nz(o.getMaloId())},
                {"Bisheriger Lieferant", nz(o.getVorversorger())},
                {o.getSignaturweg() == de.energieportal.ordering.Enums.Signaturweg.OFFLINE ? "Unterschrift (auf Papier, Scan archiviert)" : "Unterschrift (Textform)",
                        o.getUnterschriftName() + ", " + (o.getSignaturweg() == de.energieportal.ordering.Enums.Signaturweg.OFFLINE ? d(LocalDate.ofInstant(o.getUnterschriftAm(), ZONE)) : DT.format(o.getUnterschriftAm()))},
        });

        String[][] rows = consents.stream()
                .map(c -> new String[]{label(c.getTyp().name()), (c.isErteilt() ? "erteilt" : "nicht erteilt") + " · " + c.getTextVersion() + " · " + DT.format(c.getZeitpunkt())})
                .toArray(String[][]::new);
        section(doc, "Ihre Erklärungen", rows);

        doc.add(spacer());
        doc.add(new Paragraph("Widerrufsrecht", H2));
        doc.add(new Paragraph("Sie können Ihre Vertragserklärung innerhalb von 14 Tagen ohne Angabe von Gründen widerrufen. "
                + "Die vollständige Widerrufsbelehrung des Lieferanten ist Bestandteil der Vertragsunterlagen. "
                + "Widerruf online jederzeit während der Frist: " + revokeUrl, N));
        doc.add(new Paragraph("Kündigung online: " + terminateUrl, N));
        doc.add(spacer());
        doc.add(new Paragraph("Dieses Dokument wurde automatisch erstellt am " + DT.format(Instant.now())
                + ". Die Plattform vermittelt Energielieferverträge; Vertragspartner ist ausschließlich der genannte Lieferant.", S));
        doc.close();
        return out.toByteArray();
    }

    static void section(org.openpdf.text.Document doc, String title, String[][] rows) {
        doc.add(spacer());
        doc.add(new Paragraph(title, H2));
        PdfPTable table = new PdfPTable(new float[]{34, 66});
        table.setWidthPercentage(100);
        table.setSpacingBefore(4);
        for (String[] r : rows) {
            table.addCell(cell(r[0], true));
            table.addCell(cell(r[1], false));
        }
        doc.add(table);
    }

    static PdfPCell cell(String text, boolean key) {
        PdfPCell c = new PdfPCell(new Phrase(text == null ? "" : text, key ? S : N));
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderColor(LINE);
        c.setPadding(4);
        return c;
    }

    static Paragraph spacer() { Paragraph p = new Paragraph(" ", N); p.setSpacingAfter(2); return p; }
    static String eur(BigDecimal v) { return v == null ? "" : NumberFormat.getCurrencyInstance(Locale.GERMANY).format(v); }
    static String num(BigDecimal v) { return v == null ? "" : NumberFormat.getNumberInstance(Locale.GERMANY).format(v); }
    static String d(LocalDate v) { return D.format(v); }
    static String nz(String s) { return s == null || s.isBlank() ? "–" : s; }
    static String join(String... p) { return String.join(" ", java.util.Arrays.stream(p).filter(x -> x != null && !x.isBlank()).toList()); }

    static String label(String typ) {
        return switch (typ) {
            case "AGB" -> "AGB des Lieferanten";
            case "DATENSCHUTZ" -> "Datenschutzhinweise";
            case "WIDERRUFSBELEHRUNG" -> "Widerrufsbelehrung gelesen";
            case "VORZEITIGE_BELIEFERUNG" -> "Lieferbeginn vor Ende der Widerrufsfrist";
            case "KUENDIGUNGSVOLLMACHT" -> "Kündigungsvollmacht Altvertrag";
            case "SEPA_MANDAT" -> "SEPA-Lastschriftmandat";
            case "RECHNUNG_POST" -> "Rechnung per Post";
            case "WERBUNG_EMAIL" -> "Werbung per E-Mail";
            case "WERBUNG_TELEFON" -> "Werbung per Telefon";
            default -> typ;
        };
    }
}
