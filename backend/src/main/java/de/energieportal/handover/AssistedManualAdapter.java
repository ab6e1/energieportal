package de.energieportal.handover;

import de.energieportal.distribution.IntegrationsTyp;
import de.energieportal.ordering.Order;
import org.springframework.stereotype.Component;

/** Option 1 (Pilot): Plattform erzeugt geprüften Auftrag; Back-Office überträgt ihn mit Kopierhilfe ins Partnerportal. */
@Component
class AssistedManualAdapter implements SupplierGateway {
    private final HandoverRepository repo;

    AssistedManualAdapter(HandoverRepository repo) { this.repo = repo; }

    @Override public IntegrationsTyp supports() { return IntegrationsTyp.ASSISTIERT_MANUELL; }

    @Override
    public void submitOrder(Order order) {
        if (repo.findByAuftragId(order.getId()).isPresent()) return; // idempotent
        repo.save(new Handover(order.getId(), order.getDistributionId(), IntegrationsTyp.ASSISTIERT_MANUELL));
    }
}
