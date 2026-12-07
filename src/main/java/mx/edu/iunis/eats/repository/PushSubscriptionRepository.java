package mx.edu.iunis.eats.repository;

import mx.edu.iunis.eats.domain.PushSubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, UUID> {
    Optional<PushSubscription> findByEndpoint(String endpoint);
    List<PushSubscription> findByUserId(Long userId);
    void deleteByEndpoint(String endpoint);
}