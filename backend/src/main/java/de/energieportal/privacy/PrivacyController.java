package de.energieportal.privacy;

import de.energieportal.declarations.DeclarationService;
import de.energieportal.documents.DocumentService;
import de.energieportal.identity.CurrentUser;
import de.energieportal.identity.IdentityService;
import de.energieportal.ordering.Consent;
import de.energieportal.ordering.OrderService;
import de.energieportal.ordering.OrderView;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Betroffenenrechte: Auskunft/Kopie (Art. 15 Abs. 3 DSGVO) und Datenübertragbarkeit (Art. 20) als maschinenlesbares JSON.
 * Die IBAN ist maskiert, um die Folgen einer kompromittierten Sitzung zu begrenzen; die vollständige Auskunft
 * kann über das Back-Office erteilt werden.
 */
@RestController
class PrivacyController {
    private final IdentityService identity;
    private final OrderService orders;
    private final DocumentService documents;
    private final DeclarationService declarations;

    PrivacyController(IdentityService identity, OrderService orders, DocumentService documents, DeclarationService declarations) {
        this.identity = identity;
        this.orders = orders;
        this.documents = documents;
        this.declarations = declarations;
    }

    record ConsentRow(String typ, String textVersion, boolean erteilt, Instant zeitpunkt) {}
    record OrderExport(OrderView auftrag, List<ConsentRow> einwilligungen) {}

    @GetMapping("/api/me/export")
    ResponseEntity<Map<String, Object>> export() {
        CurrentUser u = identity.currentUser();
        List<OrderExport> o = orders.findByKunde(u.id()).stream()
                .map(x -> new OrderExport(OrderView.of(x), orders.consentsOf(x.getId()).stream().map(PrivacyController::row).toList()))
                .toList();
        Map<String, Object> body = Map.of(
                "erstelltAm", Instant.now(),
                "konto", u,
                "auftraege", o,
                "dokumente", documents.mine(u).stream().map(d -> Map.of("id", d.getId(), "typ", d.getTyp(), "dateiname", d.getDateiname(), "sha256", d.getSha256(), "erstelltAm", d.getCreatedAt())).toList(),
                "erklaerungen", declarations.mine(u),
                "hinweis", "Kopie Ihrer bei uns gespeicherten Daten (Art. 15 Abs. 3, Art. 20 DSGVO). Bankdaten sind maskiert.");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("meine-daten.json").build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(body);
    }

    private static ConsentRow row(Consent c) { return new ConsentRow(c.getTyp().name(), c.getTextVersion(), c.isErteilt(), c.getZeitpunkt()); }
}
