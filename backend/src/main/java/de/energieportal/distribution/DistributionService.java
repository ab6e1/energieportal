package de.energieportal.distribution;

import de.energieportal.shared.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Öffentliche Fassade: Distributionen sind Konfigurationsdatensätze, kein Code. */
@Service
public class DistributionService {
    private final DistributionRepository repo;

    DistributionService(DistributionRepository repo) { this.repo = repo; }

    public List<Distribution> all() { return repo.findAll(); }

    public Distribution get(UUID id) {
        return repo.findById(id).orElseThrow(() -> DomainException.notFound("Distribution"));
    }

    public Optional<Distribution> findByName(String name) { return repo.findByName(name); }

    @Transactional
    public Distribution create(String name, IntegrationsTyp typ, String glaeubigerId, String ansprechpartner) {
        if (repo.findByName(name).isPresent()) throw DomainException.conflict("Distribution existiert bereits.");
        return repo.save(new Distribution(name, typ, glaeubigerId, ansprechpartner));
    }
}
