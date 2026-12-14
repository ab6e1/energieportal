package de.energieportal.ordering;

import java.math.BigInteger;
import java.util.Locale;

/** Prüfungen für Bank- und Marktdaten. */
public final class Validators {
    private Validators() {}

    public static String normalizeIban(String iban) {
        return iban == null ? null : iban.replaceAll("\\s", "").toUpperCase(Locale.ROOT);
    }

    /** IBAN-Prüfung nach ISO 13616 (Modulo 97); für DE zusätzlich Länge 22. */
    public static boolean isValidIban(String raw) {
        String iban = normalizeIban(raw);
        if (iban == null || !iban.matches("[A-Z]{2}\\d{2}[A-Z0-9]{11,30}")) return false;
        if (iban.startsWith("DE") && iban.length() != 22) return false;
        String rearranged = iban.substring(4) + iban.substring(0, 4);
        StringBuilder digits = new StringBuilder();
        for (char c : rearranged.toCharArray()) {
            digits.append(Character.isDigit(c) ? String.valueOf(c) : String.valueOf(c - 'A' + 10));
        }
        return new BigInteger(digits.toString()).mod(BigInteger.valueOf(97)).intValue() == 1;
    }

    /**
     * MaLo-ID: 11 Ziffern, letzte Ziffer ist Prüfziffer (BDEW-Anwendungshilfe "Identifikatoren in der
     * Marktkommunikation"): Summe ungerader Stellen + 2 × Summe gerader Stellen (Stellen 1–10),
     * Prüfziffer = Differenz zum nächsten Vielfachen von 10 (10 → 0).
     */
    public static boolean isValidMaLoId(String malo) {
        if (malo == null || !malo.matches("[1-9]\\d{10}")) return false;
        int odd = 0, even = 0;
        for (int i = 0; i < 10; i++) {
            int d = malo.charAt(i) - '0';
            if (i % 2 == 0) odd += d; else even += d;
        }
        int check = (10 - ((odd + 2 * even) % 10)) % 10;
        return check == malo.charAt(10) - '0';
    }

    public static String maskIban(String iban) {
        if (iban == null || iban.length() < 8) return iban;
        return iban.substring(0, 4) + " **** **** " + iban.substring(iban.length() - 4);
    }
}
