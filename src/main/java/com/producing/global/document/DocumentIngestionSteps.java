package com.producing.global.document;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.producing.global.ai.chunk.Chunk;
import com.producing.global.ai.chunk.Chunker;
import com.producing.global.ai.chunk.DocumentChunk;
import com.producing.global.ai.chunk.DocumentChunkRepository;
import com.producing.global.document.storage.B2StorageService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DocumentIngestionSteps {

    private final DocumentRepository documentRepository;
    private final B2StorageService b2StorageService;
    private final Chunker chunker;
    private final DocumentChunkRepository documentChunkRepository;

    @Transactional
    public void chunk(UUID documentId){
        Document document = documentRepository.findByIdAndDeletedAtIsNull(documentId)
        .orElse(null);

        if(document==null){return;}

        String text = b2StorageService.getAsString(document.getExtractedKey());
        List<Chunk> chunks=chunker.chunk(text);
        documentChunkRepository.deleteByDocumentId(documentId);
        documentChunkRepository.saveAll(
            chunks.stream().map(chunk->DocumentChunk.from(
                document.getId(), chunk
            )).toList()
        );

        document.setStatus(DocumentStatus.EMBEDDING);
        documentRepository.save(document);


    }
    
}
