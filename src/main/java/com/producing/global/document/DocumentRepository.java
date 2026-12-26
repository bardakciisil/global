package com.producing.global.document;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface DocumentRepository extends JpaRepository<Document, UUID> {
    Optional<Document> findByIdAndWorkspace_OwnerIdAndDeletedAtIsNull(
            UUID id, UUID ownerId

    );

    Optional<Document> findByIdAndDeletedAtIsNull(UUID id);

    Optional<Document> findByWorkspace_IdAndChecksumSha256AndDeletedAtIsNull(UUID workspaceId, String checksum);

    Optional<Document> findByIdAndWorkspace_IdAndDeletedAtIsNull(
            UUID id, UUID workspaceId);

    @Query("""
            select d from Document d
            where d.workspace.id = :workspaceId and d.deletedAt is null
            and (:status is null or d.status = :status)
            and (:sourceType is null or d.sourceType =:sourceType)
            and lower(d.displayName) like lower(concat('%', :q, '%'))
            """)
    Page<Document> search(
            @Param("workspaceId") UUID workspaceId,
            @Param("status") DocumentStatus status,
            @Param("sourceType") SourceType sourceType,
            @Param("q") String q,
            Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Document d where d.id = :id and d.deletedAt is null")
    Optional<Document> findForUpdate(@Param("id") UUID id);

    @Query("select d.id from Document d where d.status in :statuses and d.deletedAt is null")
    List<UUID> findIdsByStatusIn(@Param("statuses") Collection<DocumentStatus> statuses);

    List<Document> findAllByWorkspace_IdAndDeletedAtIsNull(UUID workspaceId);

    long countByUploadedBy(UUID userId);

    List<Document> findAllByIdInAndDeletedAtIsNull(Collection<UUID> ids);

}
