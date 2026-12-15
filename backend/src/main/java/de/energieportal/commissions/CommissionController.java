package de.energieportal.commissions;

import de.energieportal.identity.IdentityService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
class CommissionController {
    private final CommissionService service;
    private final IdentityService identity;

    CommissionController(CommissionService service, IdentityService identity) {
        this.service = service;
        this.identity = identity;
    }

    @GetMapping("/api/commissions")
    CommissionService.Overview overview(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate von,
                                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bis) {
        return service.overview(identity.currentUser(), von, bis);
    }

    @GetMapping("/api/commissions/export.csv")
    ResponseEntity<byte[]> csv(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate von,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bis) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("provisionen.csv").build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(service.csv(identity.currentUser(), von, bis).getBytes(StandardCharsets.UTF_8));
    }

    record RuleRequest(@NotNull UUID distributionId, @NotBlank String sparte, @NotBlank String kundengruppe,
                       @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 2) BigDecimal fixEur,
                       @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 2) BigDecimal proMwhEur, @NotNull LocalDate gueltigAb) {}

    @GetMapping("/api/admin/commission-rules")
    List<CommissionRule> rules() { return service.rules(); }

    @PostMapping("/api/admin/commission-rules")
    ResponseEntity<CommissionRule> addRule(@Valid @RequestBody RuleRequest r) {
        return ResponseEntity.status(201).body(service.addRule(r.distributionId(), r.sparte(), r.kundengruppe(), r.fixEur(),
                r.proMwhEur(), r.gueltigAb(), identity.currentUser().id()));
    }

    record SettleRequest(@NotEmpty @Size(max = 1000) List<UUID> ids, @NotBlank @Size(max = 100) String referenz) {}

    @PostMapping("/api/admin/commissions/settle")
    Map<String, Integer> settle(@Valid @RequestBody SettleRequest r) { return Map.of("abgerechnet", service.settle(r.ids(), r.referenz())); }
}
