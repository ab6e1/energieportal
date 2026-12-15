package de.energieportal.declarations;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

interface DeclarationRepository extends JpaRepository<Declaration, UUID> {
    List<Declaration> findAllByOrderByEingangAmDesc();
    List<Declaration> findByKundeUserIdOrderByEingangAmDesc(UUID kunde);
    List<Declaration> findByAuftragIdOrderByEingangAm(UUID auftragId);
}
