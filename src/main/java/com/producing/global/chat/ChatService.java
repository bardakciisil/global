package com.producing.global.chat;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.producing.global.chat.dto.Citation;
import com.producing.global.chat.dto.MessageResponse;
import com.producing.global.config.ChatProperties;
import com.producing.global.demo.DemoLimits;
import com.producing.global.workspace.WorkspaceService;

import lombok.RequiredArgsConstructor;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private static final Duration ANSWER_TIMEOUT = Duration.ofMinutes(3);
    private static final int MAX_TITLE_LENGTH = 60;

    private final ChatRepository chatRepository;
    private final ChatMessageRepository messageRepository;
    private final WorkspaceService workspaceService;
    private final RetrievalService retrievalService;
    private final RagAssistant assistant;
    private final ChatProperties properties;
    private final DemoLimits demoLimits;
    private final ObjectMapper objectMapper;
    private final ThreadPoolTaskExecutor chatExecutor;

    @Transactional
    public Chat create(UUID workspaceId, UUID ownerId) {
        workspaceService.get(workspaceId, ownerId);
        Chat chat = chatRepository.save(Chat.create(workspaceId, ownerId));
        workspaceService.adjustChatCount(workspaceId, 1);
        return chat;
    }

    public List<Chat> list(UUID workspaceId, UUID ownerId) {
        workspaceService.get(workspaceId, ownerId);
        return chatRepository
                .findAllByWorkspaceIdAndOwnerIdAndDeletedAtIsNullOrderByLastMessageAtDesc(workspaceId, ownerId);
    }

    public Chat get(UUID chatId, UUID ownerId) {
        Chat chat = chatRepository.findByIdAndOwnerIdAndDeletedAtIsNull(chatId, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat not found"));
        // Also refuses chats of a deleted workspace.
        workspaceService.get(chat.getWorkspaceId(), ownerId);
        return chat;
    }

    public List<MessageResponse> messages(UUID chatId, UUID ownerId) {
        get(chatId, ownerId);
        return messageRepository.findAllByChatIdOrderByCreatedAt(chatId).stream()
                .map(this::toResponse).toList();
    }

    public Chat rename(UUID chatId, UUID ownerId, String title) {
        Chat chat = get(chatId, ownerId);
        chat.setTitle(title.trim());
        return chatRepository.save(chat);
    }

    @Transactional
    public void delete(UUID chatId, UUID ownerId) {
        Chat chat = get(chatId, ownerId);
        chat.softDelete();
        chatRepository.save(chat);
        workspaceService.adjustChatCount(chat.getWorkspaceId(), -1);
    }

    /**
     * Streams the answer as server-sent events: "sources" once, "token" repeatedly, then
     * "done" with the saved message, or "error".
     */
    public SseEmitter ask(UUID chatId, UUID ownerId, String question) {
        Chat chat = get(chatId, ownerId);
        demoLimits.checkQuestion(ownerId);

        List<ChatMessage> history = new ArrayList<>(messageRepository
                .findByChatIdOrderByCreatedAtDesc(chatId, Limit.of(properties.historyMessages())));
        Collections.reverse(history);

        messageRepository.save(ChatMessage.of(chatId, MessageRole.USER, question, null));
        if (Chat.DEFAULT_TITLE.equals(chat.getTitle())) {
            chat.setTitle(titleFrom(question));
        }
        chat.setLastMessageAt(Instant.now());
        chatRepository.save(chat);

        SseEmitter emitter = new SseEmitter(ANSWER_TIMEOUT.toMillis());
        chatExecutor.execute(() -> stream(emitter, chat, question, history));
        return emitter;
    }

    private void stream(SseEmitter emitter, Chat chat, String question, List<ChatMessage> history) {
        StringBuilder answer = new StringBuilder();
        List<Citation> sources = List.of();
        try {
            String query = assistant.toSearchQuery(question, history);
            sources = retrievalService.search(chat.getWorkspaceId(), query);
            send(emitter, "sources", sources);

            // Closing the stream cancels the request to the model.
            try (Stream<String> tokens = assistant.answer(question, history, sources)
                    .timeout(ANSWER_TIMEOUT).toStream(1)) {
                for (Iterator<String> it = tokens.iterator(); it.hasNext();) {
                    String token = it.next();
                    answer.append(token);
                    send(emitter, "token", Map.of("text", token));
                }
            }

            send(emitter, "done", toResponse(saveAnswer(chat, answer.toString(), sources)));
            emitter.complete();
        } catch (ClientGoneException e) {
            // The user pressed stop or closed the page: keep what they already saw.
            log.debug("Client left chat {}", chat.getId());
            if (!answer.isEmpty()) {
                saveAnswer(chat, answer.toString(), sources);
            }
            emitter.complete();
        } catch (Exception e) {
            log.error("Answering in chat {} failed", chat.getId(), e);
            try {
                send(emitter, "error", Map.of("message",
                        "The assistant could not answer right now. Please try again."));
            } catch (ClientGoneException ignored) {
                // The client is gone as well.
            }
            emitter.complete();
        }
    }

    private ChatMessage saveAnswer(Chat chat, String answer, List<Citation> sources) {
        List<Citation> used = Citations.usedIn(answer, sources);
        return messageRepository.save(ChatMessage.of(chat.getId(), MessageRole.ASSISTANT, answer,
                used.isEmpty() ? null : objectMapper.writeValueAsString(used)));
    }

    private void send(SseEmitter emitter, String event, Object data) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            throw new ClientGoneException(e);
        }
    }

    private static class ClientGoneException extends RuntimeException {
        ClientGoneException(Throwable cause) {
            super(cause);
        }
    }

    private MessageResponse toResponse(ChatMessage message) {
        List<Citation> citations = message.getCitations() == null ? List.of()
                : objectMapper.readValue(message.getCitations(), new TypeReference<List<Citation>>() {
                });
        return new MessageResponse(message.getId(), message.getRole().name(),
                message.getContent(), citations, message.getCreatedAt());
    }

    private String titleFrom(String question) {
        String title = question.strip().replaceAll("\\s+", " ");
        return title.length() <= MAX_TITLE_LENGTH ? title
                : title.substring(0, MAX_TITLE_LENGTH - 1).strip() + "…";
    }

}
