package de.energieportal.communication;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.domain.Limit;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Transaktionaler E-Mail-Versand nach dem Outbox-Muster: {@link #queue} speichert die Nachricht in der fachlichen
 * Transaktion; ein Scheduler versendet sie. Ohne konfigurierten SMTP-Server (spring.mail.host) werden Nachrichten
 * nur protokolliert (Entwicklung).
 */
@Service
public class CommunicationService {
    private static final Logger log = LoggerFactory.getLogger(CommunicationService.class);
    private static final int MAX_ATTEMPTS = 5;

    private final MessageRepository repo;
    private final ObjectProvider<JavaMailSender> mailSender;
    private final ObjectProvider<AttachmentProvider> attachments;
    private final String from;

    CommunicationService(MessageRepository repo, ObjectProvider<JavaMailSender> mailSender,
                         ObjectProvider<AttachmentProvider> attachments,
                         @Value("${energieportal.mail.from}") String from) {
        this.repo = repo;
        this.mailSender = mailSender;
        this.attachments = attachments;
        this.from = from;
    }

    @Transactional
    public UUID queue(String to, String subject, String text, UUID documentId, String bezug) {
        return repo.save(new Message(to, subject, text, documentId, bezug)).getId();
    }

    @Transactional(readOnly = true)
    public List<Message> forBezug(String bezug) { return repo.findByBezugOrderByCreatedAt(bezug); }

    @Transactional(readOnly = true)
    public List<Message> recent() { return repo.findTop200ByOrderByCreatedAtDesc(); }

    @Scheduled(fixedDelayString = "${energieportal.mail.poll-ms:5000}")
    @Transactional
    public void dispatch() {
        for (Message m : repo.findByStatusOrderByCreatedAt(Message.Status.OFFEN, Limit.of(50))) {
            JavaMailSender sender = mailSender.getIfAvailable();
            if (sender == null) {
                log.info("E-Mail (nur protokolliert, kein SMTP konfiguriert) an {}: {}", m.getEmpfaenger(), m.getBetreff());
                m.sent(Message.Status.PROTOKOLLIERT);
                continue;
            }
            try {
                MimeMessage mm = sender.createMimeMessage();
                MimeMessageHelper h = new MimeMessageHelper(mm, m.getDokumentId() != null, "UTF-8");
                h.setFrom(from);
                h.setTo(m.getEmpfaenger());
                h.setSubject(m.getBetreff());
                h.setText(m.getText(), false);
                if (m.getDokumentId() != null) {
                    AttachmentProvider p = attachments.getIfAvailable();
                    var a = p == null ? null : p.load(m.getDokumentId()).orElse(null);
                    if (a == null) throw new IllegalStateException("Anhang " + m.getDokumentId() + " nicht gefunden");
                    h.addAttachment(a.filename(), new ByteArrayResource(a.content()), a.mime());
                }
                sender.send(mm);
                m.sent(Message.Status.GESENDET);
            } catch (Exception e) {
                log.warn("Versand an {} fehlgeschlagen: {}", m.getEmpfaenger(), e.getMessage());
                m.failed(e.getMessage(), MAX_ATTEMPTS);
            }
        }
    }
}
