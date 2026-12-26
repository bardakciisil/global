package com.producing.global.chat;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatRepository extends JpaRepository<Chat, UUID> {

    Optional<Chat> findByIdAndOwnerIdAndDeletedAtIsNull(UUID id, UUID ownerId);

    List<Chat> findAllByWorkspaceIdAndOwnerIdAndDeletedAtIsNullOrderByLastMessageAtDesc(
            UUID workspaceId, UUID ownerId);

    @Modifying
    @Query("delete from Chat c where c.ownerId = :ownerId")
    void deleteAllByOwnerId(@Param("ownerId") UUID ownerId);

}
