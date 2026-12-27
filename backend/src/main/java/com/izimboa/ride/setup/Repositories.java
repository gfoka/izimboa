package com.izimboa.ride.setup;

import com.izimboa.ride.Category;
import org.springframework.data.jpa.repository.JpaRepository;

interface RideSettingsRepository extends JpaRepository<RideSettings, Short> {}

interface RideTariffRepository extends JpaRepository<RideTariff, Category> {}
