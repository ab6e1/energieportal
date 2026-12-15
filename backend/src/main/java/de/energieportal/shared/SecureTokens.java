package de.energieportal.shared;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Zufällige Zugangs-Token für Links ohne Konto (Angebot, Termin). Gespeichert wird nur der SHA-256-Hash, damit ein
 * Datenbankabzug keine gültigen Links preisgibt. 32 Byte Zufall = 256 Bit Entropie.
 */
public final class SecureTokens {
    private static final SecureRandom RNG = new SecureRandom();
    private SecureTokens() {}

    public static String newToken() {
        byte[] b = new byte[32];
        RNG.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    public static String hash(String token) {
        if (token == null) return null;
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    /** Lesbare Kennung aus einem Alphabet ohne verwechselbare Zeichen (0/O, 1/I). */
    public static String code(String prefix, int len) {
        String abc = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
        StringBuilder sb = new StringBuilder(prefix);
        for (int i = 0; i < len; i++) sb.append(abc.charAt(RNG.nextInt(abc.length())));
        return sb.toString();
    }
}
