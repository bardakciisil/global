package com.producing.global.workspace;

import java.util.UUID;

/** Published when a workspace is deleted, so its documents can be cleaned up. */
public record WorkspaceDeletedEvent(UUID workspaceId) {
}
