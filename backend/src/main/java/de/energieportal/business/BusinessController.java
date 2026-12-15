package de.energieportal.business;

import de.energieportal.documents.DocumentService;
import de.energieportal.identity.IdentityService;
import de.energieportal.shared.ClientIp;
import de.energieportal.shared.DomainException;
import de.energieportal.shared.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
class BusinessController {
    private final BusinessService service;
    private final IdentityService identity;
    private final RateLimiter limiter;
    private final de.energieportal.distribution.DistributionService distributions;

    BusinessController(BusinessService service, IdentityService identity, RateLimiter limiter,
                       de.energieportal.distribution.DistributionService distributions) {
        this.distributions = distributions;
        this.service = service;
        this.identity = identity;
        this.limiter = limiter;
    }

    // ---------- öffentlich ----------

    record InquiryRequest(@NotBlank @Size(max = 200) String firma, @NotBlank @Size(max = 200) String ansprechpartner,
                          @NotBlank @Email @Size(max = 254) String email, @Size(max = 50) String telefon,
                          @NotBlank @Pattern(regexp = "\\d{5}", message = "5 Ziffern") String plz, @Size(max = 100) String ort,
                          @Min(1) @Max(100_000_000) Integer stromKwh, @Min(1) @Max(100_000_000) Integer gasKwh,
                          @Min(1) @Max(10_000) Integer abnahmestellen, @Size(max = 4000) String nachricht,
                          @AssertTrue(message = "Bitte die Datenschutzhinweise zur Kenntnis nehmen.") boolean datenschutzGelesen) {}

    @PostMapping("/api/public/gewerbe/anfrage")
    ResponseEntity<java.util.Map<String, Object>> inquiry(@Valid @RequestBody InquiryRequest r, HttpServletRequest http) {
        String ip = ClientIp.of(http);
        limiter.check("inquiry:" + ip, 5, 3600);
        Inquiry a = service.submitInquiry(new BusinessService.InquiryData(r.firma(), r.ansprechpartner(), r.email(), r.telefon(),
                r.plz(), r.ort(), r.stromKwh(), r.gasKwh(), r.abnahmestellen(), r.nachricht()), ip);
        return ResponseEntity.status(201).body(java.util.Map.of("id", a.getId(), "eingangAm", a.getEingangAm()));
    }

    @GetMapping("/api/public/angebot/{token}")
    BusinessService.PublicOffer publicOffer(@PathVariable String token, HttpServletRequest http) {
        limiter.check("offer:" + ClientIp.of(http), 60, 3600);
        return service.byToken(token);
    }

    @GetMapping("/api/public/angebot/{token}/pdf")
    ResponseEntity<byte[]> publicOfferPdf(@PathVariable String token, HttpServletRequest http) {
        limiter.check("offer:" + ClientIp.of(http), 60, 3600);
        return file(service.offerPdfByToken(token));
    }

    record AcceptRequest(@NotBlank @Size(max = 200) String name,
                         @AssertTrue(message = "Bitte die Vertretungsberechtigung bestätigen.") boolean vertretungsberechtigt) {}

    @PostMapping("/api/public/angebot/{token}/annehmen")
    Offer accept(@PathVariable String token, @Valid @RequestBody AcceptRequest r, HttpServletRequest http) {
        String ip = ClientIp.of(http);
        limiter.check("offer:" + ip, 60, 3600);
        return service.acceptOnline(token, r.name(), ip);
    }

    @PostMapping("/api/public/angebot/{token}/ablehnen")
    Offer decline(@PathVariable String token, HttpServletRequest http) {
        limiter.check("offer:" + ClientIp.of(http), 60, 3600);
        return service.declineOnline(token);
    }

    // ---------- Vertrieb ----------

    record InquiryRow(Inquiry anfrage, List<Offer> angebote) {}

    record DistributionRef(UUID id, String name) {}

    @GetMapping("/api/vertrieb/distributions")
    List<DistributionRef> distributions() {
        return distributions.all().stream().map(d -> new DistributionRef(d.getId(), d.getName())).toList();
    }

    @GetMapping("/api/vertrieb/anfragen")
    List<Inquiry> inquiries() { return service.inquiries(); }

    @GetMapping("/api/vertrieb/anfragen/{id}")
    InquiryRow inquiry(@PathVariable UUID id) { return new InquiryRow(service.inquiry(id), service.offersOf(id)); }

    @PostMapping("/api/vertrieb/anfragen/{id}/uebernehmen")
    Inquiry assign(@PathVariable UUID id) { return service.assign(id, identity.currentUser()); }

    @PostMapping("/api/vertrieb/anfragen/{id}/verloren")
    Inquiry lost(@PathVariable UUID id) { return service.markLost(id); }

    record OfferRequest(@NotNull UUID distributionId, @NotBlank @Size(max = 200) String lieferant, @NotBlank String sparte,
                        @NotNull @Min(1) Integer jahresverbrauchKwh, @NotNull @DecimalMin("0.0001") @Digits(integer = 6, fraction = 4) BigDecimal arbeitspreisCt,
                        @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 2) BigDecimal grundpreisEurMonat,
                        @NotNull @Min(1) @Max(120) Integer laufzeitMonate, LocalDate preisgarantieBis, @NotNull LocalDate gueltigBis,
                        @Size(max = 2000) String bemerkung, @DecimalMin("0") @Digits(integer = 8, fraction = 2) BigDecimal provisionEur) {}

    @PostMapping("/api/vertrieb/anfragen/{id}/angebote")
    ResponseEntity<Offer> createOffer(@PathVariable UUID id, @Valid @RequestBody OfferRequest r) {
        return ResponseEntity.status(201).body(service.createOffer(id, new BusinessService.OfferData(r.distributionId(), r.lieferant(),
                r.sparte(), r.jahresverbrauchKwh(), r.arbeitspreisCt(), r.grundpreisEurMonat(), r.laufzeitMonate(),
                r.preisgarantieBis(), r.gueltigBis(), r.bemerkung(), r.provisionEur()), identity.currentUser()));
    }

    @PostMapping("/api/vertrieb/angebote/{id}/versenden")
    Offer send(@PathVariable UUID id) { return service.send(id, identity.currentUser()); }

    @PostMapping("/api/vertrieb/angebote/{id}/zurueckziehen")
    Offer withdraw(@PathVariable UUID id) { return service.withdraw(id); }

    @PostMapping(value = "/api/vertrieb/angebote/{id}/offline-annahme", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    Offer acceptOffline(@PathVariable UUID id, @RequestParam("unterzeichner") String unterzeichner,
                        @RequestParam("datei") MultipartFile datei) throws IOException {
        if (unterzeichner == null || unterzeichner.isBlank() || unterzeichner.length() > 200)
            throw DomainException.invalid("Bitte den Namen des Unterzeichners angeben.");
        if (datei.getSize() > BusinessService.MAX_UPLOAD) throw DomainException.invalid("Die Datei ist größer als 10 MB.");
        return service.acceptOffline(id, unterzeichner.trim(), datei.getOriginalFilename(), datei.getBytes(), identity.currentUser());
    }

    @GetMapping("/api/vertrieb/angebote/{id}/pdf")
    ResponseEntity<byte[]> offerPdf(@PathVariable UUID id, @RequestParam(defaultValue = "false") boolean unterschrieben) {
        return file(service.offerDocument(id, unterschrieben));
    }

    private static ResponseEntity<byte[]> file(DocumentService.Download d) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(d.mime()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(d.filename(), StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .body(d.content());
    }
}
