package de.energieportal.ordering;

import de.energieportal.identity.IdentityService;
import de.energieportal.ordering.Enums.ConsentTyp;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
class OrderController {
    private final OrderService service;
    private final IdentityService identity;

    OrderController(OrderService service, IdentityService identity) {
        this.service = service;
        this.identity = identity;
    }

    record SubmitRequest(Map<ConsentTyp, Boolean> einwilligungen, String unterschriftName) {}

    @PostMapping
    ResponseEntity<OrderView> create(@Valid @RequestBody OrderData data) {
        return ResponseEntity.status(201).body(OrderView.of(service.createDraft(identity.currentUser(), data)));
    }

    @PutMapping("/{id}")
    OrderView update(@PathVariable UUID id, @Valid @RequestBody OrderData data) {
        return OrderView.of(service.updateDraft(identity.currentUser(), id, data));
    }

    @GetMapping
    List<OrderView> mine() {
        return service.mine(identity.currentUser()).stream().map(OrderView::of).toList();
    }

    @GetMapping("/{id}")
    OrderView get(@PathVariable UUID id) {
        return OrderView.of(service.ownOrder(identity.currentUser(), id));
    }

    @GetMapping("/{id}/summary")
    OrderService.Summary summary(@PathVariable UUID id) {
        return service.summary(identity.currentUser(), id);
    }

    @PostMapping("/{id}/submit")
    OrderView submit(@PathVariable UUID id, @RequestBody SubmitRequest req,
                     @RequestHeader(name = "Idempotency-Key", required = false) String key,
                     HttpServletRequest http) {
        return OrderView.of(service.submit(identity.currentUser(), id, req.einwilligungen(), req.unterschriftName(),
                clientIp(http), key));
    }

    /** Hinter einem Reverse-Proxy muss server.forward-headers-strategy gesetzt werden, damit getRemoteAddr stimmt. */
    static String clientIp(HttpServletRequest http) { return http.getRemoteAddr(); }
}
