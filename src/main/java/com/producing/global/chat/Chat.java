package com.producing.global.chat;

import java.time.Instant;
import java.util.UUID;

import com.producing.global.common.SoftDeletableEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "chat")
@Getter
@Setter
@NoArgsConstructor
public class Chat extends SoftDeletableEntity {

    public static final String DEFAULT_TITLE = "New chat";

    @Column(nullable = false, updatable = false)
    private UUID workspaceId;

    @Column(nullable = false, updatable = false)
    private UUID ownerId;

    @Column(nullable = false)
    private String title = DEFAULT_TITLE;

    /** Orders the chat list by latest activity. */
    @Column(nullable = false)
    private Instant lastMessageAt = Instant.now();

    public static Chat create(UUID workspaceId, UUID ownerId) {
        Chat chat = new Chat();
        chat.setWorkspaceId(workspaceId);
        chat.setOwnerId(ownerId);
        return chat;
    }

}
