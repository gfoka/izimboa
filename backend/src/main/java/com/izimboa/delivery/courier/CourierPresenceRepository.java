package com.izimboa.delivery.courier;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface CourierPresenceRepository extends JpaRepository<CourierPresence, UUID> {

    List<CourierPresence> findByOnlineTrue();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from CourierPresence p where p.courierId = ?1")
    Optional<CourierPresence> findLocked(UUID courierId);
}
