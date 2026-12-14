package de.energieportal.handover;

import de.energieportal.catalog.TariffService;
import de.energieportal.identity.IdentityService;
import de.energieportal.ordering.Enums.OrderStatus;
import de.energieportal.ordering.Order;
import de.energieportal.ordering.OrderService;
import de.energieportal.ordering.OrderView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/backoffice")
class BackofficeController {
    private final HandoverService handovers;
    private final OrderService orders;
    private final TariffService tariffs;
    private final IdentityService identity;

    BackofficeController(HandoverService handovers, OrderService orders, TariffService tariffs, IdentityService identity) {
        this.handovers = handovers;
        this.orders = orders;
        this.tariffs = tariffs;
        this.identity = identity;
    }

    record HandoverRow(Handover uebergabe, OrderView auftrag, String tarifname) {}
    record CompleteRequest(@NotBlank @Size(max = 100) String portalAuftragsnummer) {}
    record DecisionRequest(@NotNull OrderStatus status, @Size(max = 500) String bemerkung) {}

    @GetMapping("/handovers")
    List<HandoverRow> list() {
        return handovers.all().stream().map(h -> {
            Order o = orders.get(h.getAuftragId());
            return new HandoverRow(h, OrderView.of(o), tariffs.get(o.getTariffId()).getTarifname());
        }).toList();
    }

    @GetMapping("/handovers/{id}/copy-help")
    HandoverService.CopyHelp copyHelp(@PathVariable UUID id) {
        Handover h = handovers.get(id);
        String tarif = tariffs.get(orders.get(h.getAuftragId()).getTariffId()).getTarifname();
        return handovers.copyHelp(id, identity.currentUser().id(), tarif);
    }

    @PostMapping("/handovers/{id}/claim")
    Handover claim(@PathVariable UUID id) { return handovers.claim(id, identity.currentUser().id()); }

    @PostMapping("/handovers/{id}/complete")
    Handover complete(@PathVariable UUID id, @Valid @RequestBody CompleteRequest r) {
        return handovers.complete(id, r.portalAuftragsnummer().trim(), identity.currentUser().id());
    }

    /** Rückmeldung der Distribution (Annahme/Ablehnung) manuell eintragen. */
    @PostMapping("/orders/{id}/decision")
    OrderView decide(@PathVariable UUID id, @Valid @RequestBody DecisionRequest r) {
        return OrderView.of(orders.decide(id, r.status(), identity.currentUser().id(), r.bemerkung()));
    }
}
