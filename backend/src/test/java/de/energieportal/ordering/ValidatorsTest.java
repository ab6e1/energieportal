package de.energieportal.ordering;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class ValidatorsTest {
    @Test
    void ibanModulo97() {
        assertThat(Validators.isValidIban("DE89 3704 0044 0532 0130 00")).isTrue();
        assertThat(Validators.isValidIban("DE89 3704 0044 0532 0130 01")).isFalse();
        assertThat(Validators.isValidIban("DE89370400440532013")).isFalse(); // falsche Länge
        assertThat(Validators.isValidIban(null)).isFalse();
    }

    @Test
    void maloIdPruefzifferNachBdewBeispiel() {
        // Beispiel aus der BDEW-Anwendungshilfe "Identifikatoren in der Marktkommunikation": 4137355924 → Prüfziffer 1
        assertThat(Validators.isValidMaLoId("41373559241")).isTrue();
        assertThat(Validators.isValidMaLoId("41373559242")).isFalse();
        assertThat(Validators.isValidMaLoId("4137355924")).isFalse();
        assertThat(Validators.isValidMaLoId("01373559241")).isFalse();
    }

    @Test
    void ibanMaskierung() {
        assertThat(Validators.maskIban("DE89370400440532013000")).isEqualTo("DE89 **** **** 3000");
    }

    @Test
    void ibanVerschluesselungRoundtrip() {
        var c = new IbanCryptoConverter(new de.energieportal.shared.FieldEncryptor("ZGV2LW9ubHkta2V5LWRvLW5vdC11c2UtaW4tcHJvZCE="));
        String enc = c.convertToDatabaseColumn("DE89370400440532013000");
        assertThat(enc).startsWith("v1:").doesNotContain("DE89");
        assertThat(c.convertToEntityAttribute(enc)).isEqualTo("DE89370400440532013000");
        assertThat(c.convertToDatabaseColumn("DE89370400440532013000")).isNotEqualTo(enc); // zufälliger IV
    }
}
