package com.producing.global.workspace;

import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.producing.global.workspace.dto.CreateWorkspaceRequest;
import com.producing.global.workspace.dto.UpdateWorkspaceRequest;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class WorkspaceService {

    private final WorkspaceRepository workspaceRepository;
    private final ApplicationEventPublisher events;

    @Transactional
    public Workspace create(UUID ownerId, CreateWorkspaceRequest request) {
        String name = request.name().trim();

        if (workspaceRepository.existsByOwnerAndName(ownerId, name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A workspace with this name already exists");
        }

        Workspace workspace = Workspace.create(ownerId, name, request.description());

        return workspaceRepository.save(workspace);
    }

    @Transactional(readOnly = true)
    public List<Workspace> listForOwner(UUID ownerId) {
        return workspaceRepository.findAllByOwnerIdAndDeletedAtIsNullOrderByCreatedAtDesc(ownerId);
    }

    @Transactional(readOnly = true)
    public Workspace get(UUID workspaceId, UUID ownerId) {
        return workspaceRepository.findByIdAndOwnerIdAndDeletedAtIsNull(workspaceId, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Workspace not found"));
    }

    @Transactional
    public Workspace update(UUID workspaceId, UUID ownerId, UpdateWorkspaceRequest request) {
        Workspace ws = get(workspaceId, ownerId);

        if (request.name() != null) {
            String name = request.name().trim();

            if (name.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Workspace name must not be blank");
            }

            // Only check for duplicates when the name actually changes
            // (case-insensitive, matching the repository query).
            if (!name.equalsIgnoreCase(ws.getName())
                    && workspaceRepository.existsByOwnerAndName(ownerId, name)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "A workspace with this name already exists");
            }

            ws.setName(name);
        }

        if (request.description() != null) {
            ws.setDescription(request.description());
        }

        return workspaceRepository.save(ws);
    }

    @Transactional
    public void delete(UUID workspaceId, UUID ownerId) {
        Workspace ws = get(workspaceId, ownerId);
        ws.softDelete();
        workspaceRepository.save(ws);
        events.publishEvent(new WorkspaceDeletedEvent(workspaceId));
    }

    @Transactional
    public void adjustCounters(UUID workspaceId, int docDelta, long bytesDelta) {
        workspaceRepository.adjustCounters(workspaceId, docDelta, 0, bytesDelta);
    }

    @Transactional
    public void adjustChatCount(UUID workspaceId, int delta) {
        workspaceRepository.adjustCounters(workspaceId, 0, delta, 0);
    }

}
