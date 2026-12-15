package de.energieportal.identity;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class TotpTest {
    // RFC 6238, Anhang B: Schlüssel "12345678901234567890", T = 59 s → 94287082 (8 Ziffern) → 6 Ziffern: 287082
    static final String SECRET = Totp.base32("12345678901234567890".getBytes(StandardCharsets.US_ASCII));

    @Test
    void rfc6238Testvektor() {
        assertThat(Totp.code(Totp.unbase32(SECRET), 59 / 30)).isEqualTo("287082");
        assertThat(Totp.verify(SECRET, "287082", 59)).hasValue(1);
        // RFC 6238: T = 1111111109 → 07081804 → 081804
        assertThat(Totp.verify(SECRET, "081804", 1111111109L)).isPresent();
    }

    @Test
    void falscherCodeUndFormat() {
        assertThat(Totp.verify(SECRET, "000000", 59)).isEmpty();
        assertThat(Totp.verify(SECRET, "28708", 59)).isEmpty();
        assertThat(Totp.verify(SECRET, "abcdef", 59)).isEmpty();
    }

    @Test
    void base32Roundtrip() {
        String s = Totp.newSecret();
        assertThat(s).hasSize(32);
        assertThat(Totp.base32(Totp.unbase32(s))).isEqualTo(s);
    }

    @Test
    void passwortRegeln() {
        org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class, () -> IdentityService.checkPassword("kurz", "a@b.de"));
        org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class, () -> IdentityService.checkPassword("MeinPasswort2026!", "a@b.de"));
        org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class, () -> IdentityService.checkPassword("erika.musterfrau-99", "erika.musterfrau@b.de"));
        IdentityService.checkPassword("Sonnenblume-Kevelaer-42", "a@b.de");
    }
}
