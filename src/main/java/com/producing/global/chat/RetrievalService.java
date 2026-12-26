package com.producing.global.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

import com.producing.global.ai.embed.ChunkVectorMetadata;
import com.producing.global.chat.dto.Citation;
import com.producing.global.config.ChatProperties;
import com.producing.global.document.Document;
import com.producing.global.document.DocumentRepository;

import lombok.RequiredArgsConstructor;

/** Finds the passages of a workspace that best match a question. */
@Service
@RequiredArgsConstructor
public class RetrievalService {

    private final VectorStore vectorStore;
    private final DocumentRepository documentRepository;
    private final ChatProperties properties;

    public List<Citation> search(UUID workspaceId, String question) {
        List<org.springframework.ai.document.Document> hits = vectorStore.similaritySearch(
                SearchRequest.builder()
                        .query(question)
                        .topK(properties.topK())
                        .similarityThreshold(properties.similarityThreshold())
                        .filterExpression(new FilterExpressionBuilder()
                                .eq(ChunkVectorMetadata.WORKSPACE_ID, workspaceId.toString())
                                .build())
                        .build());

        // Looking the names up also drops documents that were deleted a moment ago.
        Map<UUID, Document> documents = documentRepository
                .findAllByIdInAndDeletedAtIsNull(hits.stream().map(this::documentId).distinct().toList())
                .stream().collect(Collectors.toMap(Document::getId, Function.identity()));

        List<Citation> citations = new ArrayList<>();
        for (var hit : hits) {
            Document document = documents.get(documentId(hit));
            if (document == null) {
                continue;
            }
            Object page = hit.getMetadata().get(ChunkVectorMetadata.PAGE_NUMBER);
            citations.add(new Citation(
                    citations.size() + 1,
                    document.getId(),
                    document.getDisplayName(),
                    page instanceof Number number ? number.intValue() : null,
                    hit.getText()));
        }
        return citations;
    }

    private UUID documentId(org.springframework.ai.document.Document hit) {
        return UUID.fromString(hit.getMetadata().get(ChunkVectorMetadata.DOCUMENT_ID).toString());
    }

}
