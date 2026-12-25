package com.producing.global.ai.embed;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

import com.producing.global.ai.chunk.DocumentChunk;
import com.producing.global.config.EmbeddingProperties;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChunkEmbeddingService {

    private final VectorStore vectorStore;
    private final EmbeddingProperties embeddingProperties;

    /** Replaces all vectors of the document. The chunks must already be saved. */
    public void embedDocument(
            UUID documentId,
            UUID workspaceId,
            List<DocumentChunk> chunks) {

        // Re-chunking creates new chunk ids, so old vectors would not be overwritten.
        deleteDocument(documentId);

        if (chunks.isEmpty()) {
            return;
        }

        int batchSize = Math.max(embeddingProperties.batchSize(), 1);

        for (int from = 0; from < chunks.size(); from += batchSize) {
            int to = Math.min(from + batchSize, chunks.size());
            List<Document> batch = toDocuments(
                    documentId, workspaceId, chunks)
                    .subList(from, to);
            vectorStore.add(batch);
        }
    }

    public void deleteDocument(UUID documentId) {
        vectorStore.delete(new FilterExpressionBuilder()
                .eq(ChunkVectorMetadata.DOCUMENT_ID, documentId.toString())
                .build());
    }

    private List<Document> toDocuments(
            UUID documentId,
            UUID workspaceId,
            List<DocumentChunk> chunks) {
        List<Document> documents = new ArrayList<>(chunks.size());

        for (DocumentChunk chunk : chunks) {
            Map<String, Object> metadata = new HashMap<>();
            metadata.put(ChunkVectorMetadata.DOCUMENT_ID, documentId.toString());
            metadata.put(ChunkVectorMetadata.WORKSPACE_ID, workspaceId.toString());
            metadata.put(ChunkVectorMetadata.CHUNK_INDEX, chunk.getChunkIndex());
            metadata.put(ChunkVectorMetadata.CHAR_START, chunk.getCharStart());
            metadata.put(ChunkVectorMetadata.CHAR_END, chunk.getCharEnd());
            // Spring AI rejects null metadata values.
            if (chunk.getPageNumber() != null) {
                metadata.put(ChunkVectorMetadata.PAGE_NUMBER, chunk.getPageNumber());
            }

            Document document = Document.builder()
                    .id(ChunkVectorMetadata.vectorId(
                            documentId, chunk.getChunkIndex()))
                    .text(chunk.getContent())
                    .metadata(metadata)
                    .build();

            documents.add(document);

        }

        return documents;
    }

}
