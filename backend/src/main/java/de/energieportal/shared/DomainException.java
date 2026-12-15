package de.energieportal.shared;

import java.util.List;

/** Fachlicher Fehler mit HTTP-Status-Kategorie und optionaler Feldfehlerliste. */
public class DomainException extends RuntimeException {
    public enum Kind { NOT_FOUND, INVALID, CONFLICT, FORBIDDEN, TOO_MANY_REQUESTS }

    private final Kind kind;
    private final List<String> errors;

    public DomainException(Kind kind, String message, List<String> errors) {
        super(message);
        this.kind = kind;
        this.errors = errors == null ? List.of() : List.copyOf(errors);
    }

    public static DomainException notFound(String what) { return new DomainException(Kind.NOT_FOUND, what + " nicht gefunden.", null); }
    public static DomainException invalid(String msg) { return new DomainException(Kind.INVALID, msg, null); }
    public static DomainException invalid(String msg, List<String> errors) { return new DomainException(Kind.INVALID, msg, errors); }
    public static DomainException conflict(String msg) { return new DomainException(Kind.CONFLICT, msg, null); }
    public static DomainException tooManyRequests() { return new DomainException(Kind.TOO_MANY_REQUESTS, "Zu viele Anfragen. Bitte später erneut versuchen.", null); }
    public static DomainException forbidden() { return new DomainException(Kind.FORBIDDEN, "Keine Berechtigung.", null); }

    public Kind kind() { return kind; }
    public List<String> errors() { return errors; }
}
