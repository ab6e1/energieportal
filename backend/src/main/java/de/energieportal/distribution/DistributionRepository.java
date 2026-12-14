package de.energieportal.distribution;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

interface DistributionRepository extends JpaRepository<Distribution, UUID> {
    Optional<Distribution> findByName(String name);
}
