package com.izimboa.common.apikey;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface ApiKeyRepository extends JpaRepository<ApiKey, UUID> {

    Optional<ApiKey> findBySecretHash(String secretHash);

    List<ApiKey> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId);

    long countByOwnerIdAndRevokedAtIsNull(UUID ownerId);

    List<ApiKey> findAllByOrderByCreatedAtDesc(Pageable page);
}
