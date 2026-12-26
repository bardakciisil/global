package com.producing.global.demo;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.producing.global.chat.ChatMessageRepository;
import com.producing.global.document.DocumentRepository;
import com.producing.global.user.User;
import com.producing.global.user.UserRepository;

import lombok.RequiredArgsConstructor;

/** Checks the limits of guests. Registered users always pass. */
@Component
@RequiredArgsConstructor
public class DemoLimits {

    private final DemoProperties properties;
    private final UserRepository userRepository;
    private final DocumentRepository documentRepository;
    private final ChatMessageRepository messageRepository;

    public void checkUpload(UUID userId) {
        // Deleted documents count too, otherwise the limit could be avoided.
        if (isGuest(userId) && documentRepository.countByUploadedBy(userId) >= properties.maxDocuments()) {
            throw limit("The demo allows " + properties.maxDocuments()
                    + " documents. Create a free account to upload more.");
        }
    }

    public void checkQuestion(UUID userId) {
        if (!isGuest(userId)) {
            return;
        }
        if (messageRepository.countQuestionsOf(userId) >= properties.maxQuestions()) {
            throw limit("The demo allows " + properties.maxQuestions()
                    + " questions. Create a free account to continue.");
        }
        if (messageRepository.countGuestQuestionsSince(Instant.now().minus(Duration.ofDays(1)))
                >= properties.maxQuestionsPerDay()) {
            throw limit("The demo is very busy today. Please come back tomorrow or create a free account.");
        }
    }

    private boolean isGuest(UUID userId) {
        return userRepository.findById(userId).map(User::isGuest).orElse(false);
    }

    private ResponseStatusException limit(String message) {
        return new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, message);
    }

}
