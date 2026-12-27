package com.izimboa.ride;

import com.izimboa.ride.trip.RideDispatchProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(RideDispatchProperties.class)
class RideConfig {}
