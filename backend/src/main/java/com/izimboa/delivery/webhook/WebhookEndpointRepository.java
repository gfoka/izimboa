package com.izimboa.delivery.webhook;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface WebhookEndpointRepository extends JpaRepository<WebhookEndpoint, UUID> {}
