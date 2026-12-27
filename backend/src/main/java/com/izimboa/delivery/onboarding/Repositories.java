package com.izimboa.delivery.onboarding;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface DocumentTypeRepository extends JpaRepository<DocumentType, Integer> {
    List<DocumentType> findAllByOrderByPositionAscIdAsc();
    List<DocumentType> findByScopeOrderByPositionAscIdAsc(DocumentType.Scope scope);
    Optional<DocumentType> findByCode(String code);
}

interface CourierProfileRepository extends JpaRepository<CourierProfile, UUID> {
    List<CourierProfile> findTop200ByStatusOrderByUpdatedAtDesc(CourierProfile.Status status);
    List<CourierProfile> findTop200ByOrderByUpdatedAtDesc();
}

interface CourierDocumentRepository extends JpaRepository<CourierDocument, UUID> {
    List<CourierDocument> findByUserId(UUID userId);
    Optional<CourierDocument> findByUserIdAndTypeId(UUID userId, Integer typeId);
    List<CourierDocument> findByTypeIdAndNumberIgnoreCaseAndUserIdNot(Integer typeId, String number, UUID userId);
    /** Les documents de Course se vérifient avec l'autorisation de transporter des personnes, pas ici. */
    String BASE_TO_REVIEW = "d.reviewed = false and d.typeId in "
            + "(select t.id from DocumentType t where t.scope = com.izimboa.delivery.onboarding.DocumentType.Scope.BASE)";

    @Query("select count(d) > 0 from CourierDocument d where d.userId = ?1 and " + BASE_TO_REVIEW)
    boolean toReview(UUID userId);

    @Query("select distinct d.userId from CourierDocument d where " + BASE_TO_REVIEW)
    List<UUID> usersWithDocumentsToReview();
}

interface DocumentImageRepository extends JpaRepository<CourierDocument.Image, CourierDocument.Image.Key> {
    @Query("select i.pageId from CourierDocumentImage i where i.documentId = ?1")
    List<Integer> pageIds(UUID documentId);

    @Modifying
    @Query("delete from CourierDocumentImage i where i.documentId = ?1")
    void deleteByDocumentId(UUID documentId);
}
