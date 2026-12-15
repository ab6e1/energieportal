package de.energieportal.business;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface InquiryRepository extends JpaRepository<Inquiry, UUID> {
    List<Inquiry> findAllByOrderByEingangAmDesc();
}

interface OfferRepository extends JpaRepository<Offer, UUID> {
    List<Offer> findByAnfrageIdOrderByCreatedAt(UUID anfrageId);
    Optional<Offer> findByTokenHash(String tokenHash);
}
