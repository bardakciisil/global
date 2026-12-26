package com.producing.global.document;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.producing.global.config.StorageProperties;
import com.producing.global.demo.DemoLimits;
import com.producing.global.document.dto.DocumentContentResponse;
import com.producing.global.document.storage.B2StorageService;
import com.producing.global.document.storage.PresignedUrl;
import com.producing.global.document.storage.StorageKeyFactory;
import com.producing.global.workspace.Workspace;
import com.producing.global.workspace.WorkspaceDeletedEvent;
import com.producing.global.workspace.WorkspaceService;

import lombok.RequiredArgsConstructor;
import software.amazon.awssdk.core.exception.SdkException;

@Service
@RequiredArgsConstructor
public class DocumentService {

        static final String STORAGE_WRITE_FAILED = "STORAGE_WRITE_FAILED";

        private static final Duration DOWNLOAD_TTL = Duration.ofMinutes(10);

        private final WorkspaceService workspaceService;
        private final B2StorageService b2StorageService;
        private final DocumentValidator documentValidator;
        private final LimitProperties limitProperties;
        private final DocumentRepository documentRepository;
        private final StorageProperties storageProperties;
        private final StorageKeyFactory storageKeyFactory;
        private final DocumentIngestionService ingestionService;
        private final DocumentPurger purger;
        private final DemoLimits demoLimits;
        private final TransactionTemplate transaction;
        private final ThreadPoolTaskExecutor ingestionExecutor;

        public Document upload(
                        UUID workspaceId,
                        UUID ownerId,
                        MultipartFile file,
                        String displayNameOverride) {

                Workspace workspace = workspaceService.get(workspaceId, ownerId);
                demoLimits.checkUpload(ownerId);

                DocumentValidator.ValidatedUpload validated = documentValidator.validate(file);

                Document doc = documentRepository
                                .findByWorkspace_IdAndChecksumSha256AndDeletedAtIsNull(
                                                workspaceId, validated.checksumSha256())
                                .orElse(null);

                // Only a document whose file never reached storage is uploaded again;
                // anything else is a duplicate (processing failures go through retry).
                if (doc != null && !isStorageWriteFailed(doc)) {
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
                        doc.markFailed(STORAGE_WRITE_FAILED,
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

                ingestionService.submit(doc.getId());

                return doc;
        }

        public Document get(UUID documentId, UUID ownerId) {
                return documentRepository.findByIdAndWorkspace_OwnerIdAndDeletedAtIsNull(documentId, ownerId)
                                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                                                "Document not found"));
        }

        public Page<Document> search(
                        UUID workspaceId,
                        UUID ownerId,
                        DocumentStatus status,
                        SourceType sourceType,
                        String q,
                        Pageable pageable) {
                workspaceService.get(workspaceId, ownerId);
                String normalizedQ = q == null ? "" : q;
                return documentRepository.search(
                                workspaceId,
                                status,
                                sourceType,
                                normalizedQ,
                                pageable);
        }

        public PresignedUrl presignDownload(UUID documentId, UUID userId) {
                Document doc = get(documentId, userId);
                if (doc.getStatus() == DocumentStatus.PENDING || isStorageWriteFailed(doc)) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT,
                                        "The file of this document was never stored");
                }
                return b2StorageService.presignGet(doc.getStorageKey(), DOWNLOAD_TTL);
        }

        public DocumentContentResponse getContent(
                        UUID documentId,
                        UUID ownerId,
                        int offset,
                        int limit) {
                Document doc = get(documentId, ownerId);
                if (doc.getStatus() != DocumentStatus.READY
                                || doc.getExtractedKey() == null) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT,
                                        "This document has not finished processing yet");
                }

                String full = b2StorageService.getAsString(doc.getExtractedKey());
                int from = Math.min(Math.max(offset, 0), full.length());
                // Clamp the length first: from + limit could overflow.
                int length = Math.min(Math.max(limit, 0), full.length() - from);
                String content = full.substring(from, from + length);
                return new DocumentContentResponse(content, from, length, full.length());
        }

        public Document retry(UUID documentId, UUID ownerId) {
                Document doc = get(documentId, ownerId);
                if (doc.getStatus() != DocumentStatus.FAILED) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT,
                                        "Only a failed document can be retried");
                }
                if (isStorageWriteFailed(doc)) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT,
                                        "The file was never stored - please upload it again");
                }

                doc.setStatus(DocumentStatus.UPLOADED);
                doc.setErrorCode(null);
                doc.setErrorMessage(null);
                doc = documentRepository.save(doc);
                ingestionService.submit(doc.getId());
                return doc;
        }

        public void delete(UUID documentId, UUID ownerId) {
                get(documentId, ownerId);
                softDelete(documentId);
        }

        @TransactionalEventListener
        public void onWorkspaceDeleted(WorkspaceDeletedEvent event) {
                ingestionExecutor.execute(() -> documentRepository
                                .findAllByWorkspace_IdAndDeletedAtIsNull(event.workspaceId())
                                .forEach(doc -> softDelete(doc.getId())));
        }

        private void softDelete(UUID documentId) {
                Document deleted = transaction.execute(tx -> {
                        Document doc = documentRepository.findForUpdate(documentId).orElse(null);
                        if (doc == null) {
                                return null;
                        }
                        doc.softDelete();
                        documentRepository.save(doc);

                        // Documents are only counted once their file has been stored.
                        if (doc.getStatus() != DocumentStatus.PENDING && !isStorageWriteFailed(doc)) {
                                workspaceService.adjustCounters(
                                                doc.getWorkspace().getId(), -1, -doc.getSizeBytes());
                        }
                        return doc;
                });
                if (deleted != null) {
                        ingestionExecutor.execute(() -> purger.purge(deleted));
                }
        }

        private boolean isStorageWriteFailed(Document doc) {
                return doc.getStatus() == DocumentStatus.FAILED
                                && STORAGE_WRITE_FAILED.equals(doc.getErrorCode());
        }

        private void assertWithinQuota(Workspace workspace, long additionalBytes) {
                long limit = limitProperties.workspaceBytes();
                if (workspace.getBytesUsed() + additionalBytes > limit) {
                        throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE,
                                        "This workspace is limited to " + limit + " bytes");
                }
        }

}
