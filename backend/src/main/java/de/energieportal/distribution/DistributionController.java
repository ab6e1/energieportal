package de.energieportal.distribution;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/distributions")
class DistributionController {
    private final DistributionService service;

    DistributionController(DistributionService service) { this.service = service; }

    record CreateRequest(@NotBlank String name, @NotNull IntegrationsTyp integrationsTyp, String glaeubigerId, String ansprechpartner) {}

    @GetMapping
    List<Distribution> list() { return service.all(); }

    @PostMapping
    Distribution create(@Valid @RequestBody CreateRequest r) {
        return service.create(r.name(), r.integrationsTyp(), r.glaeubigerId(), r.ansprechpartner());
    }
}
