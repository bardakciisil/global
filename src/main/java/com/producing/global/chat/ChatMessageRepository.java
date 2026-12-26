package com.producing.global.chat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, UUID> {

    List<ChatMessage> findAllByChatIdOrderByCreatedAt(UUID chatId);

    List<ChatMessage> findByChatIdOrderByCreatedAtDesc(UUID chatId, Limit limit);

    @Query("select count(m) from ChatMessage m where m.role = MessageRole.USER "
            + "and m.chatId in (select c.id from Chat c where c.ownerId = :ownerId)")
    long countQuestionsOf(@Param("ownerId") UUID ownerId);

    @Query("select count(m) from ChatMessage m where m.role = MessageRole.USER and m.createdAt > :since "
            + "and m.chatId in (select c.id from Chat c where c.ownerId in "
            + "(select u.id from User u where u.guest = true))")
    long countGuestQuestionsSince(@Param("since") Instant since);

    @Modifying
    @Query("delete from ChatMessage m where m.chatId in "
            + "(select c.id from Chat c where c.ownerId = :ownerId)")
    void deleteAllOf(@Param("ownerId") UUID ownerId);

}
