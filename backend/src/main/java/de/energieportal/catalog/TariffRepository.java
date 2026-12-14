package de.energieportal.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface TariffRepository extends JpaRepository<Tariff, UUID> {
    List<Tariff> findByStatusAndSparteAndKundengruppe(TariffStatus status, Sparte sparte, Kundengruppe kundengruppe);
    List<Tariff> findByTarifKeyOrderByVersionDesc(UUID tarifKey);
    @Query("select coalesce(max(t.version), 0) from Tariff t where t.tarifKey = ?1")
    int maxVersion(UUID tarifKey);
    Optional<Tariff> findFirstByTarifKeyAndStatus(UUID tarifKey, TariffStatus status);
    List<Tariff> findAllByOrderByCreatedAtDesc();
}
