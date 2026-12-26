package com.producing.global.chat;

import java.util.UUID;

import com.producing.global.common.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "chat_message", indexes = @Index(columnList = "chat_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatMessage extends BaseEntity {

    @Column(name = "chat_id", nullable = false, updatable = false)
    private UUID chatId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private MessageRole role;

    @Column(nullable = false, updatable = false, columnDefinition = "text")
    private String content;

    /** The cited sources as JSON, or null when there are none. */
    @Column(updatable = false, columnDefinition = "text")
    private String citations;

    public static ChatMessage of(UUID chatId, MessageRole role, String content, String citations) {
        ChatMessage message = new ChatMessage();
        message.chatId = chatId;
        message.role = role;
        message.content = content;
        message.citations = citations;
        return message;
    }

}
