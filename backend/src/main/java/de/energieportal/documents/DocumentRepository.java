package de.energieportal.documents;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface DocumentRepository extends JpaRepository<Document, UUID> {
    List<Document> findByKundeUserIdOrderByCreatedAtDesc(UUID kunde);
    Optional<Document> findFirstByAuftragIdAndTyp(UUID auftragId, Document.Typ typ);
}
