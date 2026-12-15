package de.energieportal.communication;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/backoffice/messages")
class MessageAdminController {
    private final CommunicationService service;

    MessageAdminController(CommunicationService service) { this.service = service; }

    record Row(java.util.UUID id, String empfaenger, String betreff, Message.Status status, int versuche,
               String letzterFehler, java.time.Instant createdAt, java.time.Instant gesendetAm, String bezug) {}

    @GetMapping
    List<Row> recent() {
        return service.recent().stream().map(m -> new Row(m.getId(), m.getEmpfaenger(), m.getBetreff(), m.getStatus(),
                m.getVersuche(), m.getLetzterFehler(), m.getCreatedAt(), m.getGesendetAm(), m.getBezug())).toList();
    }
}
