package de.energieportal.assisted;

import de.energieportal.documents.Document;
import de.energieportal.documents.DocumentService;
import de.energieportal.identity.CurrentUser;
import de.energieportal.identity.IdentityService;
import de.energieportal.identity.PasswordResetService;
import de.energieportal.ordering.Enums.ConsentTyp;
import de.energieportal.ordering.Order;
import de.energieportal.ordering.OrderData;
import de.energieportal.ordering.OrderService;
import de.energieportal.ordering.OrderView;
import de.energieportal.shared.DomainException;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

/**
 * Auftragserfassung durch den Vertrieb (Telefon, Hausbesuch, Messe) mit Offline-Abschluss:
 * Entwurf erfassen → Formular drucken → Kunde unterschreibt → Scan hochladen → Auftrag ist eingereicht.
 * Der Kunde erhält die Bestätigung mit Vertragszusammenfassung per E-Mail und eine Einladung zum Kundenkonto.
 */
@RestController
@RequestMapping("/api/vertrieb/auftraege")
class AssistedOrderController {
    static final long MAX_UPLOAD = 10L * 1024 * 1024;

    private final OrderService orders;
    private final DocumentService documents;
    private final IdentityService identity;
    private final PasswordResetService accounts;

    AssistedOrderController(OrderService orders, DocumentService documents, IdentityService identity, PasswordResetService accounts) {
        this.orders = orders;
        this.documents = documents;
        this.identity = identity;
        this.accounts = accounts;
    }

    record Detail(OrderView auftrag, List<String> fehlendeAngaben) {}

    @GetMapping
    List<OrderView> mine() { return orders.capturedBy(identity.currentUser()).stream().map(OrderView::of).toList(); }

    @PostMapping
    @Transactional
    ResponseEntity<OrderView> create(@Valid @RequestBody OrderData data) {
        CurrentUser staff = identity.currentUser();
        if (blank(data.email()) || blank(data.vorname()) || blank(data.nachname()))
            throw DomainException.invalid("Für die Erfassung werden Vorname, Nachname und E-Mail des Kunden benötigt.");
        CurrentUser kunde = accounts.ensureCustomer(data.email(), data.vorname(), data.nachname());
        return ResponseEntity.status(201).body(OrderView.of(orders.createDraftFor(staff, kunde, data)));
    }

    @GetMapping("/{id}")
    Detail get(@PathVariable UUID id) {
        Order o = own(id);
        return new Detail(OrderView.of(o), o.getStatus() == de.energieportal.ordering.Enums.OrderStatus.ENTWURF ? orders.missingForOffline(id) : List.of());
    }

    @PutMapping("/{id}")
    OrderView update(@PathVariable UUID id, @Valid @RequestBody OrderData data) {
        own(id);
        return OrderView.of(orders.updateDraft(identity.currentUser(), id, data));
    }

    @GetMapping("/{id}/formular")
    ResponseEntity<byte[]> form(@PathVariable UUID id) {
        own(id);
        List<String> missing = orders.missingForOffline(id);
        if (!missing.isEmpty()) throw DomainException.invalid("Vor dem Druck bitte vervollständigen.", missing);
        CurrentUser u = identity.currentUser();
        return file(documents.orderForm(id, u.vorname() + " " + u.nachname()));
    }

    @PostMapping(value = "/{id}/offline", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    OrderView submitOffline(@PathVariable UUID id, @RequestParam("unterschriftName") String unterschriftName,
                            @RequestParam("unterschriebenAm") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate unterschriebenAm,
                            @RequestParam(value = "einwilligungen", required = false) List<ConsentTyp> einwilligungen,
                            @RequestParam("datei") MultipartFile datei,
                            @RequestHeader(name = "Idempotency-Key", required = false) String key) throws IOException {
        Order o = own(id);
        byte[] pdf = datei.getBytes();
        if (pdf.length < 5 || pdf.length > MAX_UPLOAD) throw DomainException.invalid("Bitte den Scan als PDF bis 10 MB hochladen.");
        if (!(pdf[0] == '%' && pdf[1] == 'P' && pdf[2] == 'D' && pdf[3] == 'F' && pdf[4] == '-')) throw DomainException.invalid("Die Datei ist kein PDF.");
        Map<ConsentTyp, Boolean> given = new EnumMap<>(ConsentTyp.class);
        if (einwilligungen != null) einwilligungen.forEach(c -> given.put(c, true));
        UUID scan = documents.store(Document.Typ.AUFTRAG_UNTERSCHRIEBEN, o.getId(), o.getKundeUserId(),
                "Auftrag-unterschrieben-" + o.getNachname() + ".pdf", "application/pdf", pdf);
        Order submitted = orders.submitOffline(identity.currentUser(), id, given, unterschriftName, unterschriebenAm, scan, key);
        accounts.inviteIfNotActivated(submitted.getKundeUserId(),
                "Ihr Auftrag " + submitted.getVertragskennung() + " wurde von unserem Vertrieb erfasst. Für Sie wurde ein Kundenkonto angelegt.");
        return OrderView.of(submitted);
    }

    @GetMapping("/{id}/scan")
    ResponseEntity<byte[]> scan(@PathVariable UUID id) {
        Order o = own(id);
        if (o.getUnterschriftDokumentId() == null) throw DomainException.notFound("Scan");
        return file(documents.downloadChecked(o.getUnterschriftDokumentId()));
    }

    private Order own(UUID id) {
        CurrentUser u = identity.currentUser();
        Order o = orders.get(id);
        if (!o.isErfasstDurchVertrieb() || (!o.getErfasstVonUserId().equals(u.id()) && !u.has(de.energieportal.identity.Role.ADMIN)))
            throw DomainException.notFound("Auftrag");
        return o;
    }

    private static boolean blank(String s) { return s == null || s.isBlank(); }

    private static ResponseEntity<byte[]> file(DocumentService.Download d) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(d.mime()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(d.filename(), StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store").body(d.content());
    }
}
