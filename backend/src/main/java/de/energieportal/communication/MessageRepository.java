package de.energieportal.communication;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

interface MessageRepository extends JpaRepository<Message, UUID> {
    List<Message> findByStatusOrderByCreatedAt(Message.Status status, Limit limit);
    List<Message> findByBezugOrderByCreatedAt(String bezug);
    List<Message> findTop200ByOrderByCreatedAtDesc();
}
