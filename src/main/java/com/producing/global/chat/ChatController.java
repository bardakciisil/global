package com.producing.global.chat;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.producing.global.chat.dto.AskRequest;
import com.producing.global.chat.dto.ChatResponse;
import com.producing.global.chat.dto.MessageResponse;
import com.producing.global.chat.dto.RenameChatRequest;
import com.producing.global.common.ApiResponse;
import com.producing.global.security.CurrentUser;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @PostMapping("/api/v1/workspaces/{wsId}/chats")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ChatResponse> create(@CurrentUser UUID userId, @PathVariable UUID wsId) {
        return ApiResponse.ok(ChatResponse.from(chatService.create(wsId, userId)));
    }

    @GetMapping("/api/v1/workspaces/{wsId}/chats")
    public ApiResponse<List<ChatResponse>> list(@CurrentUser UUID userId, @PathVariable UUID wsId) {
        return ApiResponse.ok(chatService.list(wsId, userId).stream().map(ChatResponse::from).toList());
    }

    @PatchMapping("/api/v1/chats/{chatId}")
    public ApiResponse<ChatResponse> rename(@CurrentUser UUID userId, @PathVariable UUID chatId,
            @Valid @RequestBody RenameChatRequest request) {
        return ApiResponse.ok(ChatResponse.from(chatService.rename(chatId, userId, request.title())));
    }

    @DeleteMapping("/api/v1/chats/{chatId}")
    public ApiResponse<Void> delete(@CurrentUser UUID userId, @PathVariable UUID chatId) {
        chatService.delete(chatId, userId);
        return ApiResponse.ok();
    }

    @GetMapping("/api/v1/chats/{chatId}/messages")
    public ApiResponse<List<MessageResponse>> messages(@CurrentUser UUID userId, @PathVariable UUID chatId) {
        return ApiResponse.ok(chatService.messages(chatId, userId));
    }

    @PostMapping(path = "/api/v1/chats/{chatId}/messages", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter ask(@CurrentUser UUID userId, @PathVariable UUID chatId,
            @Valid @RequestBody AskRequest request) {
        return chatService.ask(chatId, userId, request.content().trim());
    }

}
