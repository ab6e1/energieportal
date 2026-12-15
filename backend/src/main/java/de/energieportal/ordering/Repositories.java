package de.energieportal.ordering;

import de.energieportal.ordering.Enums.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface OrderRepository extends JpaRepository<Order, UUID> {
    List<Order> findByKundeUserIdOrderByCreatedAtDesc(UUID kunde);
    List<Order> findByStatusInOrderByUpdatedAtDesc(List<OrderStatus> status);
    Optional<Order> findByIdempotencyKey(String key);
    Optional<Order> findByVertragskennung(String kennung);
    boolean existsByVertragskennung(String kennung);
    List<Order> findByErfasstVonUserIdAndKundeUserIdNotOrderByCreatedAtDesc(UUID erfasstVon, UUID notKunde);
}

interface ConsentRepository extends JpaRepository<Consent, UUID> {
    List<Consent> findByAuftragId(UUID auftragId);
}
