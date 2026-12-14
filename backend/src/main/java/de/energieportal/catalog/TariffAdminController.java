package de.energieportal.catalog;

import de.energieportal.identity.IdentityService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/tariffs")
class TariffAdminController {
    private final TariffService service;
    private final IdentityService identity;

    TariffAdminController(TariffService service, IdentityService identity) {
        this.service = service;
        this.identity = identity;
    }

    record AdminTariff(Tariff tariff, List<String> fehlendePflichtangaben) {
        static AdminTariff of(Tariff t) { return new AdminTariff(t, t.missingMandatoryFields()); }
    }

    @GetMapping
    List<AdminTariff> list() { return service.allForAdmin().stream().map(AdminTariff::of).toList(); }

    @PostMapping
    AdminTariff create(@RequestBody TariffData data) {
        return AdminTariff.of(service.createDraft(data, identity.currentUser().id()));
    }

    @PutMapping("/{id}")
    AdminTariff update(@PathVariable UUID id, @RequestBody TariffData data) {
        return AdminTariff.of(service.updateDraft(id, data));
    }

    @PostMapping("/{id}/new-version")
    AdminTariff newVersion(@PathVariable UUID id) {
        return AdminTariff.of(service.createNewVersion(id, identity.currentUser().id()));
    }

    @PostMapping("/{id}/release")
    AdminTariff release(@PathVariable UUID id) {
        return AdminTariff.of(service.release(id, identity.currentUser().id()));
    }
}
