package de.energieportal.business;

import org.openpdf.text.*;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Angebotsdokument für Gewerbekunden (Nettopreise). */
final class OfferPdf {
    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final Font H1 = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
    private static final Font H2 = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
    private static final Font N = FontFactory.getFont(FontFactory.HELVETICA, 9);
    private static final Font B = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9);
    private static final Font S = FontFactory.getFont(FontFactory.HELVETICA, 7.5f, Font.NORMAL, new Color(90, 90, 90));
    private static final Color LINE = new Color(210, 210, 215);

    private OfferPdf() {}

    static byte[] render(Offer o, Inquiry a, String vermittler, String acceptUrl) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 56, 56, 56, 56);
        PdfWriter.getInstance(doc, out);
        doc.addTitle("Angebot " + o.getNummer());
        doc.addCreator("Energieportal");
        doc.open();
        doc.add(new Paragraph("Angebot " + o.getNummer(), H1));
        doc.add(new Paragraph("für " + a.getFirma() + ", z. Hd. " + a.getAnsprechpartner() + "   ·   gültig bis " + D.format(o.getGueltigBis()), N));
        doc.add(new Paragraph(" ", N));
        doc.add(new Paragraph("Vielen Dank für Ihr Interesse. Auf Grundlage Ihrer Angaben unterbreiten wir Ihnen als Vermittler "
                + "folgendes Angebot des unten genannten Lieferanten. Alle Preise verstehen sich netto zuzüglich der gesetzlichen "
                + "Umsatzsteuer sowie ggf. gesetzlich festgelegter Umlagen in der jeweils gültigen Höhe.", N));
        doc.add(new Paragraph(" ", N));
        doc.add(new Paragraph("Konditionen", H2));
        PdfPTable t = new PdfPTable(new float[]{2f, 3f});
        t.setWidthPercentage(100);
        row(t, "Lieferant", o.getLieferant());
        row(t, "Sparte", "STROM".equals(o.getSparte()) ? "Strom" : "Erdgas");
        row(t, "Abnahmestelle(n)", a.getAbnahmestellen() + " · PLZ " + a.getPlz() + (a.getOrt() == null ? "" : " " + a.getOrt()));
        row(t, "Jahresverbrauch (Prognose)", a(o.getJahresverbrauchKwh()) + " kWh");
        row(t, "Arbeitspreis (netto)", num(o.getArbeitspreisCt(), 4) + " ct/kWh");
        row(t, "Grundpreis (netto)", num(o.getGrundpreisEurMonat(), 2) + " € pro Monat");
        row(t, "Voraussichtliche Jahreskosten (netto)", num(o.getJahreskostenNettoEur(), 2) + " €");
        row(t, "Vertragslaufzeit", o.getLaufzeitMonate() + " Monate");
        row(t, "Preisgarantie", o.getPreisgarantieBis() == null ? "keine" : "bis " + D.format(o.getPreisgarantieBis()) + " (ohne Steuern, Abgaben, Umlagen)");
        if (o.getBemerkung() != null) row(t, "Hinweise", o.getBemerkung());
        row(t, "Ihr Ansprechpartner", vermittler);
        doc.add(t);
        doc.add(new Paragraph(" ", N));
        doc.add(new Paragraph("Annahme", H2));
        doc.add(new Paragraph("Sie können das Angebot bis zum " + D.format(o.getGueltigBis()) + " online annehmen, " + acceptUrl + "."
                + "\nAlternativ senden Sie uns dieses Dokument unterschrieben zurück. Der Liefervertrag kommt mit der Bestätigung "
                + "durch den Lieferanten zustande; maßgeblich sind dessen Allgemeine Geschäftsbedingungen.", N));
        doc.add(new Paragraph(" ", N));
        doc.add(new Paragraph("\n\n______________________________          ______________________________\nOrt, Datum                                              Unterschrift, Firmenstempel", N));
        doc.add(new Paragraph(" ", N));
        doc.add(new Paragraph("Dieses Angebot wurde elektronisch erstellt. Hinweis: Gewerbekunden steht kein gesetzliches "
                + "Widerrufsrecht für Verbraucher zu (§ 312g BGB gilt nur für Verbraucherverträge).", S));
        doc.close();
        return out.toByteArray();
    }

    private static void row(PdfPTable t, String k, String v) {
        t.addCell(cell(k, B));
        t.addCell(cell(v, N));
    }

    private static PdfPCell cell(String s, Font f) {
        PdfPCell c = new PdfPCell(new Phrase(s == null ? "" : s, f));
        c.setBorderColor(LINE);
        c.setPadding(5);
        return c;
    }

    private static String num(BigDecimal v, int digits) {
        NumberFormat f = NumberFormat.getNumberInstance(Locale.GERMANY);
        f.setMinimumFractionDigits(2);
        f.setMaximumFractionDigits(digits);
        return f.format(v);
    }

    private static String a(int v) { return NumberFormat.getIntegerInstance(Locale.GERMANY).format(v); }
}
