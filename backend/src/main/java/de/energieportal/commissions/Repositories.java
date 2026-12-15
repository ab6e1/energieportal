package de.energieportal.commissions;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface CommissionRuleRepository extends JpaRepository<CommissionRule, UUID> {
    Optional<CommissionRule> findFirstByDistributionIdAndSparteAndKundengruppeAndGueltigAbLessThanEqualOrderByGueltigAbDescCreatedAtDesc(
            UUID distributionId, String sparte, String kundengruppe, LocalDate stichtag);
    List<CommissionRule> findAllByOrderByGueltigAbDesc();
}

interface CommissionRepository extends JpaRepository<Commission, UUID> {
    Optional<Commission> findByQuelleAndQuelleId(Commission.Quelle quelle, UUID quelleId);
    List<Commission> findByEntstandenAmBetweenOrderByEntstandenAmDesc(Instant von, Instant bis);
    List<Commission> findByVermittlerUserIdAndEntstandenAmBetweenOrderByEntstandenAmDesc(UUID user, Instant von, Instant bis);
}
