package com.izimboa.ride.driver;

import com.izimboa.ride.Category;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface RideDriverRepository extends JpaRepository<RideDriver, UUID> {

    List<RideDriver> findByCategoryAndStatus(Category category, RideDriver.Status status);

    List<RideDriver> findTop200ByOrderByUpdatedAtDesc();

    boolean existsByPlateAndUserIdNot(String plate, UUID userId);
}
