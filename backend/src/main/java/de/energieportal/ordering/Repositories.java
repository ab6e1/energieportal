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
}

interface ConsentRepository extends JpaRepository<Consent, UUID> {
    List<Consent> findByAuftragId(UUID auftragId);
}
