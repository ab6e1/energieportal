package de.energieportal.documents;

import de.energieportal.catalog.TariffService;
import de.energieportal.communication.AttachmentProvider;
import de.energieportal.communication.CommunicationService;
import de.energieportal.identity.CurrentUser;
import de.energieportal.ordering.Events.OrderSubmitted;
import de.energieportal.ordering.Order;
import de.energieportal.ordering.OrderService;
import de.energieportal.shared.DomainException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Dokumente (Architektur: Modul Verträge & Dokumente). Ablage über die Datenbank; S3-Adapter folgt im Betrieb. */
@Service
public class DocumentService implements AttachmentProvider {
    private final DocumentRepository repo;
    private final OrderService orders;
    private final TariffService tariffs;
    private final CommunicationService communication;
    private final String baseUrl;

    DocumentService(DocumentRepository repo, OrderService orders, TariffService tariffs, CommunicationService communication,
                    @Value("${energieportal.public-base-url}") String baseUrl) {
        this.repo = repo;
        this.orders = orders;
        this.tariffs = tariffs;
        this.communication = communication;
        this.baseUrl = baseUrl;
    }

    /** R6: Bestätigung mit Vertragszusammenfassung als PDF erzeugen und per E-Mail versenden (Outbox, nach Commit). */
    @ApplicationModuleListener
    void on(OrderSubmitted e) {
        if (repo.findFirstByAuftragIdAndTyp(e.orderId(), Document.Typ.AUFTRAGSBESTAETIGUNG).isPresent()) return; // idempotent
        Order o = orders.get(e.orderId());
        byte[] pdf = OrderConfirmationPdf.render(o, tariffs.view(o.getTariffId(), o.getJahresverbrauchKwh()),
                orders.consentsOf(o.getId()), baseUrl + "/widerrufen?kennung=" + o.getVertragskennung(), baseUrl + "/kuendigen");
        Document d = repo.save(new Document(Document.Typ.AUFTRAGSBESTAETIGUNG, o.getId(), o.getKundeUserId(),
                "Auftragsbestaetigung-" + o.getVertragskennung() + ".pdf", "application/pdf", pdf, sha256(pdf)));
        communication.queue(o.getEmail(), "Ihr Auftrag " + o.getVertragskennung() + " ist eingegangen",
                """
                Guten Tag %s %s,

                vielen Dank für Ihren Auftrag. Im Anhang finden Sie die Eingangsbestätigung mit der Vertragszusammenfassung.
                Ihre Vertragskennung: %s

                Der Liefervertrag kommt mit der Bestätigung durch den Lieferanten zustande.
                Widerruf online: %s/widerrufen?kennung=%s
                Kündigung online: %s/kuendigen

                Mit freundlichen Grüßen
                Ihr Energieportal
                """.formatted(nz(o.getAnrede()), o.getNachname(), o.getVertragskennung(), baseUrl, o.getVertragskennung(), baseUrl),
                d.getId(), "Auftrag:" + o.getId());
    }

    @Transactional(readOnly = true)
    public List<Document> mine(CurrentUser user) { return repo.findByKundeUserIdOrderByCreatedAtDesc(user.id()); }

    public record Download(String filename, String mime, byte[] content) {}

    @Transactional(readOnly = true)
    public Download download(CurrentUser user, UUID id) {
        Document d = repo.findById(id).orElseThrow(() -> DomainException.notFound("Dokument"));
        if (!user.isStaff() && !user.id().equals(d.getKundeUserId())) throw DomainException.notFound("Dokument");
        return new Download(d.getDateiname(), d.getMime(), d.getInhalt());
    }

    /** Vorausgefülltes Auftragsformular zum Unterschreiben (Vertrieb, Offline-Abschluss). */
    @Transactional(readOnly = true)
    public Download orderForm(UUID orderId, String vermittler) {
        Order o = orders.get(orderId);
        byte[] pdf = OrderFormPdf.render(o, tariffs.view(o.getTariffId(), o.getJahresverbrauchKwh()), vermittler, baseUrl + "/widerrufen");
        return new Download("Auftragsformular-" + o.getNachname() + ".pdf", "application/pdf", pdf);
    }

    /** Ablage eines von einem anderen Modul erzeugten oder hochgeladenen Dokuments; liefert die Dokument-ID. */
    @Transactional
    public UUID store(Document.Typ typ, UUID bezugId, UUID kundeUserId, String filename, String mime, byte[] content) {
        if (content == null || content.length == 0) throw DomainException.invalid("Die Datei ist leer.");
        return repo.save(new Document(typ, bezugId, kundeUserId, filename, mime, content, sha256(content))).getId();
    }

    /** Für Module, die die Berechtigung selbst geprüft haben (z. B. Zugriff per Angebots-Link). */
    @Transactional(readOnly = true)
    public Download downloadChecked(UUID id) {
        Document d = repo.findById(id).orElseThrow(() -> DomainException.notFound("Dokument"));
        return new Download(d.getDateiname(), d.getMime(), d.getInhalt());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Attachment> load(UUID documentId) {
        return repo.findById(documentId).map(d -> new Attachment(d.getDateiname(), d.getMime(), d.getInhalt()));
    }

    static String sha256(byte[] b) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b)); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }

    private static String nz(String s) { return s == null ? "" : s; }
}
