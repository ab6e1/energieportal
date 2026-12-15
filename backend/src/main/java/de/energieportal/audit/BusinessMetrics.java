package de.energieportal.audit;

import de.energieportal.business.BusinessEvents;
import de.energieportal.declarations.DeclarationEvents.DeclarationReceived;
import de.energieportal.identity.AuthEvents;
import de.energieportal.ordering.Events.OrderStatusChanged;
import de.energieportal.ordering.Events.OrderSubmitted;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Fachliche Kennzahlen für Prometheus (ohne personenbezogene Daten): Aufträge, Statuswechsel, Erklärungen,
 * Gewerbe-Anfragen/-Annahmen, fehlgeschlagene Anmeldungen (Alarmierung bei Brute-Force-Wellen).
 */
@Component
class BusinessMetrics {
    private final MeterRegistry registry;

    BusinessMetrics(MeterRegistry registry) { this.registry = registry; }

    @EventListener
    void on(OrderSubmitted e) { registry.counter("energieportal_auftraege_eingereicht").increment(); }

    @EventListener
    void on(OrderStatusChanged e) { registry.counter("energieportal_auftraege_status", "status", e.neu().name()).increment(); }

    @EventListener
    void on(DeclarationReceived e) { registry.counter("energieportal_erklaerungen", "typ", e.typ().name()).increment(); }

    @EventListener
    void on(BusinessEvents.InquiryReceived e) { registry.counter("energieportal_gewerbe_anfragen").increment(); }

    @EventListener
    void on(BusinessEvents.OfferAccepted e) { registry.counter("energieportal_gewerbe_angebote_angenommen", "weg", e.weg()).increment(); }

    @EventListener
    void on(AuthEvents.LoginFailed e) { registry.counter("energieportal_anmeldung_fehlgeschlagen", "gesperrt", String.valueOf(e.locked())).increment(); }
}
