package com.producing.global.document;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.producing.global.ai.chunk.DocumentChunkRepository;
import com.producing.global.ai.embed.ChunkEmbeddingService;
import com.producing.global.document.storage.B2StorageService;

import lombok.RequiredArgsConstructor;

/** Removes the vectors, chunks and stored files of a deleted document. */
@Component
@RequiredArgsConstructor
public class DocumentPurger {

    private static final Logger log = LoggerFactory.getLogger(DocumentPurger.class);

    private final ChunkEmbeddingService chunkEmbeddingService;
    private final DocumentChunkRepository documentChunkRepository;
    private final B2StorageService b2StorageService;

    public void purge(Document document) {
        attempt(document, () -> chunkEmbeddingService.deleteDocument(document.getId()));
        attempt(document, () -> documentChunkRepository.deleteByDocumentId(document.getId()));
        attempt(document, () -> b2StorageService.delete(document.getStorageKey()));
        if (document.getExtractedKey() != null) {
            attempt(document, () -> b2StorageService.delete(document.getExtractedKey()));
        }
    }

    // One failing cleanup must not stop the others; the document itself is already hidden.
    private void attempt(Document document, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException e) {
            log.warn("Cleanup of document {} was incomplete", document.getId(), e);
        }
    }

}
