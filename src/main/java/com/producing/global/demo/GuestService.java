package com.producing.global.demo;

import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.producing.global.chat.ChatMessageRepository;
import com.producing.global.chat.ChatRepository;
import com.producing.global.security.JwtService;
import com.producing.global.user.User;
import com.producing.global.user.UserRepository;
import com.producing.global.user.dto.AuthResponse;
import com.producing.global.user.dto.UserResponse;
import com.producing.global.workspace.WorkspaceService;
import com.producing.global.workspace.dto.CreateWorkspaceRequest;

import lombok.RequiredArgsConstructor;

/** Every visitor gets a private guest user, which is removed again after a while. */
@Service
@RequiredArgsConstructor
public class GuestService {

    private static final Logger log = LoggerFactory.getLogger(GuestService.class);

    private final DemoProperties properties;
    private final UserRepository userRepository;
    private final WorkspaceService workspaceService;
    private final ChatRepository chatRepository;
    private final ChatMessageRepository messageRepository;
    private final JwtService jwtService;
    private final TransactionTemplate transaction;

    @Transactional
    public AuthResponse create() {
        if (!properties.enabled()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "The demo is not available");
        }
        User guest = userRepository.save(User.guest());
        workspaceService.create(guest.getId(), new CreateWorkspaceRequest("My documents", null));
        return new AuthResponse(
                jwtService.generateAccessToken(guest.getId(), guest.getEmail(),
                        guest.getRole().name(), properties.lifetime()),
                UserResponse.from(guest));
    }

    @Scheduled(initialDelayString = "PT2M", fixedDelayString = "PT30M")
    public void removeExpired() {
        for (User guest : userRepository.findAllByGuestTrueAndCreatedAtBefore(
                Instant.now().minus(properties.lifetime()))) {
            try {
                transaction.executeWithoutResult(tx -> remove(guest.getId()));
            } catch (RuntimeException e) {
                log.warn("Guest {} could not be removed, trying again later", guest.getId(), e);
            }
        }
    }

    private void remove(UUID guestId) {
        // Deleting a workspace also removes its files, chunks and vectors.
        workspaceService.listForOwner(guestId)
                .forEach(workspace -> workspaceService.delete(workspace.getId(), guestId));
        messageRepository.deleteAllOf(guestId);
        chatRepository.deleteAllByOwnerId(guestId);
        userRepository.deleteById(guestId);
    }

}
