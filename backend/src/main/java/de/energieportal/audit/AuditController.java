package de.energieportal.audit;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/audit")
class AuditController {
    private final AuditService audit;

    AuditController(AuditService audit) { this.audit = audit; }

    @GetMapping
    List<AuditService.Entry> forObject(@RequestParam String objektId) { return audit.forObject(objektId); }

    @GetMapping("/verify")
    Map<String, Object> verify() {
        long bad = audit.verifyChain();
        return Map.of("intakt", bad < 0, "ersterFehlerSeq", bad);
    }
}
