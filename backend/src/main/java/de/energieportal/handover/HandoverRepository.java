package de.energieportal.handover;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface HandoverRepository extends JpaRepository<Handover, UUID> {
    Optional<Handover> findByAuftragId(UUID auftragId);
    List<Handover> findAllByOrderByCreatedAtDesc();
}
