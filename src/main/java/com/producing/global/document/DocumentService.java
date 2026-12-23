package com.producing.global.document;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.producing.global.config.StorageProperties;
import com.producing.global.document.storage.B2StorageService;
import com.producing.global.document.storage.StorageKeyFactory;
import com.producing.global.workspace.Workspace;
import com.producing.global.workspace.WorkspaceService;

import lombok.RequiredArgsConstructor;
import software.amazon.awssdk.core.exception.SdkException;

@Service
@RequiredArgsConstructor
public class DocumentService {

    private final WorkspaceService workspaceService;
    private final B2StorageService b2StorageService;
    private final DocumentValidator documentValidator;
    private final LimitProperties limitProperties;
    private final DocumentRepository documentRepository;
    private final StorageProperties storageProperties;
    private final StorageKeyFactory storageKeyFactory;

    public Document upload(
            UUID workspaceId,
            UUID ownerId,
            MultipartFile file,
            String displayNameOverride) {

        Workspace workspace = workspaceService.get(workspaceId, ownerId);

        DocumentValidator.ValidatedUpload validated = documentValidator.validate(file);

        Document doc = documentRepository
                .findByWorkspace_IdAndChecksumSha256AndDeletedAtIsNull(
                        workspaceId, validated.checksumSha256())
                .orElse(null);

        // A failed upload may be retried; anything else is a duplicate.
        if (doc != null && doc.getStatus() != DocumentStatus.FAILED) {
            return doc;
        }

        assertWithinQuota(workspace, validated.sizeBytes());

        if (doc == null) {
            String displayName = displayNameOverride != null && !displayNameOverride.isBlank()
                    ? displayNameOverride
                    : file.getOriginalFilename();

            // Saved first because the storage key needs the generated id.
            doc = documentRepository.save(Document.create(
                    workspace,
                    ownerId,
                    displayName,
                    file.getOriginalFilename(),
                    validated.sourceType(),
                    validated.mimeType(),
                    validated.sizeBytes(),
                    validated.checksumSha256(),
                    storageProperties.bucket(),
                    "pending"));

            doc.setStorageKey(storageKeyFactory.originalKey(
                    workspaceId, doc.getId(), file.getOriginalFilename()));
        }

        try (InputStream in = file.getInputStream()) {
            b2StorageService.put(
                    doc.getStorageKey(), in, validated.sizeBytes(), validated.mimeType());
        } catch (IOException | UncheckedIOException | SdkException e) {
            doc.markFailed("STORAGE_WRITE_FAILED",
                    "Could not upload the file - please try again");
            documentRepository.save(doc);

            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not upload the file - please try again", e);
        }

        doc.setStatus(DocumentStatus.UPLOADED);
        doc.setErrorCode(null);
        doc.setErrorMessage(null);
        doc = documentRepository.save(doc);

        workspaceService.adjustCounters(workspaceId, 1, validated.sizeBytes());

        return doc;
    }

    private void assertWithinQuota(Workspace workspace, long additionalBytes) {
        long limit = limitProperties.workspaceBytes();
        if (workspace.getBytesUsed() + additionalBytes > limit) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE,
                    "This workspace is limited to " + limit + " bytes");
        }
    }

}
