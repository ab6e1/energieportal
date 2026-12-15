package de.energieportal.documents;

import de.energieportal.identity.IdentityService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/documents")
class DocumentController {
    private final DocumentService service;
    private final IdentityService identity;

    DocumentController(DocumentService service, IdentityService identity) {
        this.service = service;
        this.identity = identity;
    }

    record Row(UUID id, Document.Typ typ, UUID auftragId, String dateiname, int groesse, String sha256, Instant createdAt) {}

    @GetMapping
    List<Row> mine() {
        return service.mine(identity.currentUser()).stream()
                .map(d -> new Row(d.getId(), d.getTyp(), d.getAuftragId(), d.getDateiname(), d.getGroesse(), d.getSha256(), d.getCreatedAt()))
                .toList();
    }

    @GetMapping("/{id}")
    ResponseEntity<byte[]> download(@PathVariable UUID id) {
        DocumentService.Download d = service.download(identity.currentUser(), id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(d.mime()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(d.filename(), StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(d.content());
    }
}
