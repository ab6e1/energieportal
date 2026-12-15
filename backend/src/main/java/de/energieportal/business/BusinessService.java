package de.energieportal.business;

import de.energieportal.business.BusinessEvents.*;
import de.energieportal.communication.CommunicationService;
import de.energieportal.distribution.DistributionService;
import de.energieportal.documents.Document;
import de.energieportal.documents.DocumentService;
import de.energieportal.identity.CurrentUser;
import de.energieportal.identity.IdentityService;
import de.energieportal.identity.Role;
import de.energieportal.shared.DomainException;
import de.energieportal.shared.SecureTokens;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * Gewerbekunden: Anfrage → (Termin) → individuelles Angebot → Annahme online per Link oder offline per
 * unterschriebenem Dokument. Die Übergabe an den Lieferanten erfolgt wie bei Privatkunden über das Back-Office.
 */
@Service
public class BusinessService {
    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    static final long MAX_UPLOAD = 10L * 1024 * 1024;

    private final InquiryRepository inquiries;
    private final OfferRepository offers;
    private final DistributionService distributions;
    private final DocumentService documents;
    private final CommunicationService communication;
    private final IdentityService identity;
    private final ApplicationEventPublisher events;
    private final String baseUrl;
    private final String dsVersion;

    BusinessService(InquiryRepository inquiries, OfferRepository offers, DistributionService distributions,
                    DocumentService documents, CommunicationService communication, IdentityService identity,
                    ApplicationEventPublisher events, @Value("${energieportal.public-base-url}") String baseUrl,
                    @Value("${energieportal.legal-text-versions.datenschutz}") String dsVersion) {
        this.inquiries = inquiries;
        this.offers = offers;
        this.distributions = distributions;
        this.documents = documents;
        this.communication = communication;
        this.identity = identity;
        this.events = events;
        this.baseUrl = baseUrl;
        this.dsVersion = dsVersion;
    }

    public record InquiryData(String firma, String ansprechpartner, String email, String telefon, String plz, String ort,
                              Integer stromKwh, Integer gasKwh, Integer abnahmestellen, String nachricht) {}

    @Transactional
    public Inquiry submitInquiry(InquiryData d, String ip) {
        if ((d.stromKwh() == null || d.stromKwh() <= 0) && (d.gasKwh() == null || d.gasKwh() <= 0))
            throw DomainException.invalid("Bitte den Jahresverbrauch für Strom und/oder Gas angeben.");
        Inquiry a = inquiries.save(new Inquiry(d.firma().trim(), d.ansprechpartner().trim(), d.email().trim().toLowerCase(),
                blank(d.telefon()), d.plz().trim(), blank(d.ort()), pos(d.stromKwh()), pos(d.gasKwh()),
                d.abnahmestellen() == null || d.abnahmestellen() < 1 ? 1 : d.abnahmestellen(), blank(d.nachricht()), dsVersion, ip));
        communication.queue(a.getEmail(), "Ihre Anfrage ist eingegangen",
                "Guten Tag " + a.getAnsprechpartner() + ",\n\nvielen Dank für Ihre Anfrage für " + a.getFirma()
                        + ". Ein Ansprechpartner meldet sich in Kürze, um einen Beratungstermin zu vereinbaren und Ihnen ein "
                        + "individuelles Angebot zu erstellen.\n\nReferenz: " + a.getId() + "\n\nIhr Energieportal\n",
                null, "Anfrage:" + a.getId());
        events.publishEvent(new InquiryReceived(a.getId(), a.getFirma(), ip));
        return a;
    }

    // ---------- Vertrieb ----------

    @Transactional(readOnly = true)
    public List<Inquiry> inquiries() { return inquiries.findAllByOrderByEingangAmDesc(); }

    @Transactional(readOnly = true)
    public Inquiry inquiry(UUID id) { return inquiries.findById(id).orElseThrow(() -> DomainException.notFound("Anfrage")); }

    @Transactional(readOnly = true)
    public List<Offer> offersOf(UUID anfrageId) { return offers.findByAnfrageIdOrderByCreatedAt(anfrageId); }

    @Transactional
    public Inquiry assign(UUID id, CurrentUser user) {
        Inquiry a = inquiry(id);
        a.assign(user.id());
        return a;
    }

    @Transactional
    public Inquiry markLost(UUID id) {
        Inquiry a = inquiry(id);
        a.status(Inquiry.Status.VERLOREN);
        return a;
    }

    public record OfferData(UUID distributionId, String lieferant, String sparte, Integer jahresverbrauchKwh,
                            BigDecimal arbeitspreisCt, BigDecimal grundpreisEurMonat, Integer laufzeitMonate,
                            LocalDate preisgarantieBis, LocalDate gueltigBis, String bemerkung, BigDecimal provisionEur) {}

    @Transactional
    public Offer createOffer(UUID anfrageId, OfferData d, CurrentUser user) {
        Inquiry a = inquiry(anfrageId);
        if (a.getStatus() == Inquiry.Status.GEWONNEN || a.getStatus() == Inquiry.Status.VERLOREN)
            throw DomainException.conflict("Die Anfrage ist abgeschlossen.");
        distributions.get(d.distributionId());
        if (!"STROM".equals(d.sparte()) && !"GAS".equals(d.sparte())) throw DomainException.invalid("Sparte muss STROM oder GAS sein.");
        if (d.gueltigBis() == null || d.gueltigBis().isBefore(LocalDate.now())) throw DomainException.invalid("Die Gültigkeit muss in der Zukunft liegen.");
        if (d.preisgarantieBis() != null && d.preisgarantieBis().isBefore(LocalDate.now())) throw DomainException.invalid("Die Preisgarantie liegt in der Vergangenheit.");
        if (d.arbeitspreisCt().signum() <= 0 || d.grundpreisEurMonat().signum() < 0) throw DomainException.invalid("Preise müssen positiv sein.");
        if (d.provisionEur() != null && d.provisionEur().signum() < 0) throw DomainException.invalid("Provision darf nicht negativ sein.");
        if (a.getZugewiesenUserId() == null) a.assign(user.id());
        return offers.save(new Offer(a.getId(), uniqueNumber(), d.distributionId(), d.lieferant().trim(), d.sparte(),
                d.jahresverbrauchKwh(), d.arbeitspreisCt(), d.grundpreisEurMonat(), d.laufzeitMonate(), d.preisgarantieBis(),
                d.gueltigBis(), blank(d.bemerkung()), d.provisionEur(), user.id()));
    }

    /** Erzeugt das PDF, einen neuen Annahme-Link (alte Links werden ungültig) und versendet beides per E-Mail. */
    @Transactional
    public Offer send(UUID offerId, CurrentUser user) {
        Offer o = offer(offerId);
        Inquiry a = inquiry(o.getAnfrageId());
        String token = SecureTokens.newToken();
        String url = baseUrl + "/angebot/" + token;
        String vermittler = user.vorname() + " " + user.nachname() + " (" + user.email() + ")";
        byte[] pdf = OfferPdf.render(o, a, vermittler, "über den persönlichen Link in unserer E-Mail");
        UUID doc = documents.store(Document.Typ.GEWERBE_ANGEBOT, o.getId(), null, "Angebot-" + o.getNummer() + ".pdf", "application/pdf", pdf);
        try { o.send(SecureTokens.hash(token), doc); } catch (IllegalStateException e) { throw DomainException.conflict(e.getMessage()); }
        a.status(Inquiry.Status.ANGEBOT_VERSENDET);
        communication.queue(a.getEmail(), "Ihr Angebot " + o.getNummer(),
                "Guten Tag " + a.getAnsprechpartner() + ",\n\nanbei erhalten Sie unser Angebot " + o.getNummer() + " für "
                        + a.getFirma() + ". Es ist gültig bis " + D.format(o.getGueltigBis()) + ".\n\nOnline ansehen und annehmen:\n"
                        + url + "\n\nDer Link ist persönlich – bitte nicht weitergeben.\n\nMit freundlichen Grüßen\n" + vermittler + "\n",
                doc, "Angebot:" + o.getId());
        events.publishEvent(new OfferSent(o.getId(), o.getNummer(), user.id()));
        return o;
    }

    @Transactional
    public Offer withdraw(UUID offerId) {
        Offer o = offer(offerId);
        try { o.withdraw(); } catch (IllegalStateException e) { throw DomainException.conflict(e.getMessage()); }
        return o;
    }

    /** Offline-Annahme: unterschriebenes Angebot (PDF) hochladen. */
    @Transactional
    public Offer acceptOffline(UUID offerId, String unterzeichner, String filename, byte[] pdf, CurrentUser user) {
        if (pdf == null || pdf.length < 5 || pdf.length > MAX_UPLOAD) throw DomainException.invalid("Bitte ein PDF bis 10 MB hochladen.");
        if (!(pdf[0] == '%' && pdf[1] == 'P' && pdf[2] == 'D' && pdf[3] == 'F' && pdf[4] == '-'))
            throw DomainException.invalid("Die Datei ist kein PDF.");
        Offer o = offer(offerId);
        UUID doc = documents.store(Document.Typ.GEWERBE_ANNAHME_UNTERSCHRIEBEN, o.getId(), null,
                "Annahme-" + o.getNummer() + ".pdf", "application/pdf", pdf);
        return accept(o, Offer.AnnahmeWeg.OFFLINE, unterzeichner, null, doc, user.id());
    }

    // ---------- Kunde per Link ----------

    public record PublicOffer(Offer angebot, String firma, String ansprechpartner, boolean abgelaufen) {}

    @Transactional(readOnly = true)
    public PublicOffer byToken(String token) {
        Offer o = byTokenRaw(token);
        Inquiry a = inquiry(o.getAnfrageId());
        return new PublicOffer(o, a.getFirma(), a.getAnsprechpartner(), o.isExpired());
    }

    @Transactional
    public Offer acceptOnline(String token, String name, String ip) {
        Offer o = byTokenRaw(token);
        return accept(o, Offer.AnnahmeWeg.ONLINE, name.trim(), ip, null, null);
    }

    @Transactional
    public Offer declineOnline(String token) {
        Offer o = byTokenRaw(token);
        try { o.decline(); } catch (IllegalStateException e) { throw DomainException.conflict(e.getMessage()); }
        return o;
    }

    @Transactional(readOnly = true)
    public DocumentService.Download offerPdfByToken(String token) {
        Offer o = byTokenRaw(token);
        return documents.downloadChecked(o.getDokumentId());
    }

    @Transactional(readOnly = true)
    public DocumentService.Download offerDocument(UUID offerId, boolean unterschrieben) {
        Offer o = offer(offerId);
        UUID id = unterschrieben ? o.getUnterschriftDokumentId() : o.getDokumentId();
        if (id == null) throw DomainException.notFound("Dokument");
        return documents.downloadChecked(id);
    }

    private Offer accept(Offer o, Offer.AnnahmeWeg weg, String name, String ip, UUID doc, UUID akteur) {
        try { o.accept(weg, name, ip, doc); } catch (IllegalStateException e) { throw DomainException.conflict(e.getMessage()); }
        Inquiry a = inquiry(o.getAnfrageId());
        a.status(Inquiry.Status.GEWONNEN);
        // Andere offene Angebote derselben Anfrage zurückziehen.
        offers.findByAnfrageIdOrderByCreatedAt(a.getId()).stream()
                .filter(x -> !x.getId().equals(o.getId()) && (x.getStatus() == Offer.Status.VERSENDET || x.getStatus() == Offer.Status.ENTWURF))
                .forEach(Offer::withdraw);
        UUID vermittler = a.getZugewiesenUserId() != null ? a.getZugewiesenUserId() : o.getErstelltVon();
        communication.queue(a.getEmail(), "Bestätigung: Angebot " + o.getNummer() + " angenommen",
                "Guten Tag " + a.getAnsprechpartner() + ",\n\nwir bestätigen den Eingang Ihrer Annahme des Angebots " + o.getNummer()
                        + " (" + (weg == Offer.AnnahmeWeg.ONLINE ? "online durch " + name : "schriftlich, unterzeichnet von " + name)
                        + "). Wir leiten den Auftrag an " + o.getLieferant() + " weiter; der Liefervertrag kommt mit dessen "
                        + "Bestätigung zustande.\n\nIhr Energieportal\n", null, "Angebot:" + o.getId());
        identity.findById(vermittler).filter(u -> u.has(Role.VERTRIEB) || u.has(Role.ADMIN)).ifPresent(u ->
                communication.queue(u.email(), "Angebot " + o.getNummer() + " angenommen (" + a.getFirma() + ")",
                        "Das Angebot " + o.getNummer() + " wurde " + (weg == Offer.AnnahmeWeg.ONLINE ? "online" : "offline")
                                + " angenommen. Bitte die Übergabe an den Lieferanten veranlassen.\n", null, "Angebot:" + o.getId()));
        events.publishEvent(new OfferAccepted(o.getId(), o.getNummer(), o.getDistributionId(), o.getSparte(),
                o.getJahresverbrauchKwh(), o.getProvisionEur(), vermittler, weg.name(), name, ip));
        return o;
    }

    private Offer byTokenRaw(String token) {
        if (token == null || token.length() < 20 || token.length() > 100) throw DomainException.notFound("Angebot");
        return offers.findByTokenHash(SecureTokens.hash(token)).orElseThrow(() -> DomainException.notFound("Angebot"));
    }

    Offer offer(UUID id) { return offers.findById(id).orElseThrow(() -> DomainException.notFound("Angebot")); }

    private String uniqueNumber() {
        // 32^6 ≈ 1 Mrd. Kombinationen; Kollision durch Unique-Constraint zusätzlich abgesichert.
        return SecureTokens.code("AN-", 6);
    }

    private static Integer pos(Integer v) { return v == null || v <= 0 ? null : v; }
    private static String blank(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
