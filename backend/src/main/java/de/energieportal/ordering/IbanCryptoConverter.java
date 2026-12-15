package de.energieportal.ordering;

import de.energieportal.shared.FieldEncryptor;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.springframework.stereotype.Component;

/** Verschlüsselt die IBAN auf Spaltenebene (AES-256-GCM, siehe FieldEncryptor). */
@Component
@Converter
class IbanCryptoConverter implements AttributeConverter<String, String> {
    private final FieldEncryptor enc;

    IbanCryptoConverter(FieldEncryptor enc) { this.enc = enc; }

    @Override public String convertToDatabaseColumn(String plain) { return enc.encrypt(plain); }
    @Override public String convertToEntityAttribute(String db) { return enc.decrypt(db); }
}
