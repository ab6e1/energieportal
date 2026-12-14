package de.energieportal.catalog;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tariffs")
class TariffController {
    private final TariffService service;

    TariffController(TariffService service) { this.service = service; }

    @GetMapping
    List<TariffView> search(@RequestParam String plz, @RequestParam Sparte sparte,
                            @RequestParam(name = "verbrauchKwh") int kwh,
                            @RequestParam(defaultValue = "PRIVAT") Kundengruppe kundengruppe) {
        return service.search(plz, sparte, kundengruppe, kwh);
    }

    @GetMapping("/{id}")
    TariffView get(@PathVariable UUID id, @RequestParam(name = "verbrauchKwh", required = false) Integer kwh) {
        return service.view(id, kwh);
    }
}
