package de.energieportal.identity;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import java.util.UUID;

interface PasswordTokenRepository extends JpaRepository<PasswordToken, String> {
    /** Alte, noch offene Tokens entwerten, wenn ein neues ausgestellt wird. */
    @Modifying
    @Query("update PasswordToken t set t.genutztAm = CURRENT_TIMESTAMP where t.userId = :userId and t.genutztAm is null")
    void invalidateAll(UUID userId);
}
