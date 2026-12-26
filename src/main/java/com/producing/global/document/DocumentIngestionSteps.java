package com.producing.global.document;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.producing.global.ai.chunk.Chunk;
import com.producing.global.ai.chunk.Chunker;
import com.producing.global.ai.chunk.DocumentChunk;
import com.producing.global.ai.chunk.DocumentChunkRepository;
import com.producing.global.ai.embed.ChunkEmbeddingService;
import com.producing.global.document.extract.ExtractionResult;
import com.producing.global.document.extract.PdfTextExtractor;
import com.producing.global.document.storage.B2StorageService;
import com.producing.global.document.storage.StorageKeyFactory;

import lombok.RequiredArgsConstructor;

/**
 * The steps that turn an uploaded PDF into searchable chunks. Slow network calls run
 * outside transactions; each step returns false when the document was deleted meanwhile.
 */
@Service
@RequiredArgsConstructor
public class DocumentIngestionSteps {

    private final DocumentRepository documentRepository;
    private final B2StorageService b2StorageService;
    private final StorageKeyFactory storageKeyFactory;
    private final PdfTextExtractor extractor;
    private final Chunker chunker;
    private final DocumentChunkRepository documentChunkRepository;
    private final ChunkEmbeddingService chunkEmbeddingService;
    private final TransactionTemplate transaction;

    public boolean extract(UUID documentId) throws IOException {
        if (!setStatus(documentId, DocumentStatus.EXTRACTING)) {
            return false;
        }
        Document document = documentRepository.findById(documentId).orElseThrow();

        ExtractionResult result;
        try (InputStream in = b2StorageService.get(document.getStorageKey())) {
            result = extractor.extract(in);
        }
        if (result.text().isBlank()) {
            throw new IngestionException("NO_TEXT",
                    "No readable text was found in this PDF.");
        }

        String key = storageKeyFactory.extractedKey(document.getWorkspace().getId(), documentId);
        byte[] bytes = result.text().getBytes(StandardCharsets.UTF_8);
        b2StorageService.put(key, new ByteArrayInputStream(bytes), bytes.length,
                "text/plain; charset=utf-8");

        return update(documentId, d -> {
            d.setExtractedKey(key);
            d.setPageCount(result.pageCount());
            d.setCharCount(result.charCount());
            d.setStatus(DocumentStatus.CHUNKING);
        });
    }

    public boolean chunk(UUID documentId) {
        Document document = documentRepository.findByIdAndDeletedAtIsNull(documentId).orElse(null);
        if (document == null) {
            return false;
        }

        List<Chunk> chunks = chunker.chunk(b2StorageService.getAsString(document.getExtractedKey()));

        return update(documentId, d -> {
            documentChunkRepository.deleteByDocumentId(documentId);
            documentChunkRepository.saveAll(chunks.stream()
                    .map(chunk -> DocumentChunk.from(documentId, chunk))
                    .toList());
            d.setStatus(DocumentStatus.EMBEDDING);
        });
    }

    public boolean embed(UUID documentId) {
        Document document = documentRepository.findByIdAndDeletedAtIsNull(documentId).orElse(null);
        if (document == null) {
            return false;
        }

        chunkEmbeddingService.embedDocument(documentId, document.getWorkspace().getId(),
                documentChunkRepository.findByDocumentIdOrderByChunkIndex(documentId));

        return setStatus(documentId, DocumentStatus.READY);
    }

    public void fail(UUID documentId, String code, String message) {
        update(documentId, d -> d.markFailed(code, message));
    }

    private boolean setStatus(UUID documentId, DocumentStatus status) {
        return update(documentId, d -> d.setStatus(status));
    }

    /** Locks the row, so a delete at the same moment is never overwritten. */
    private boolean update(UUID documentId, Consumer<Document> change) {
        return Boolean.TRUE.equals(transaction.execute(tx -> {
            Document document = documentRepository.findForUpdate(documentId).orElse(null);
            if (document == null) {
                return false;
            }
            change.accept(document);
            documentRepository.save(document);
            return true;
        }));
    }

}
