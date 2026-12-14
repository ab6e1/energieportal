package de.energieportal.handover;

import de.energieportal.distribution.IntegrationsTyp;
import de.energieportal.ordering.Order;

/**
 * Lieferanten-Port (Architektur: SupplierGateway). Je Integrationsweg eine Implementierung:
 * AssistedManualAdapter (Pilot POWERCOWNT), später FileExchangeAdapter und ApiAdapter.
 */
public interface SupplierGateway {
    IntegrationsTyp supports();

    /** Übermittelt einen eingereichten Auftrag. Muss idempotent je Auftrag sein. */
    void submitOrder(Order order);
}
