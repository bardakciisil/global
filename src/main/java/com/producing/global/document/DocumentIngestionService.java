package com.producing.global.document;

import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

/** Runs extract, chunk and embed in the background after an upload. */
@Service
@RequiredArgsConstructor
public class DocumentIngestionService {

    private static final Logger log = LoggerFactory.getLogger(DocumentIngestionService.class);

    private final DocumentIngestionSteps steps;
    private final DocumentRepository documentRepository;
    private final DocumentPurger purger;
    private final ThreadPoolTaskExecutor ingestionExecutor;

    public void submit(UUID documentId) {
        ingestionExecutor.execute(() -> process(documentId));
    }

    void process(UUID documentId) {
        try {
            boolean finished = steps.extract(documentId)
                    && steps.chunk(documentId)
                    && steps.embed(documentId);
            if (finished) {
                log.info("Document {} is ready", documentId);
            } else {
                // Deleted while processing: remove anything written after the delete.
                documentRepository.findById(documentId).ifPresent(purger::purge);
            }
        } catch (IngestionException e) {
            steps.fail(documentId, e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("Processing document {} failed", documentId, e);
            steps.fail(documentId, "PROCESSING_FAILED",
                    "The document could not be processed. Please try again.");
        }
    }

    /** Continues work that was interrupted by a restart. Assumes a single server instance. */
    @EventListener(ApplicationReadyEvent.class)
    public void resumeInterrupted() {
        documentRepository.findIdsByStatusIn(List.of(DocumentStatus.PENDING))
                .forEach(id -> steps.fail(id, DocumentService.STORAGE_WRITE_FAILED,
                        "The upload was interrupted. Please upload the file again."));

        documentRepository.findIdsByStatusIn(List.of(
                DocumentStatus.UPLOADED, DocumentStatus.EXTRACTING,
                DocumentStatus.CHUNKING, DocumentStatus.EMBEDDING))
                .forEach(this::submit);
    }

}
