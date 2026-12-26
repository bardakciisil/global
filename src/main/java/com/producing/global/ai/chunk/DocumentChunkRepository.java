package com.producing.global.ai.chunk;

import java.util.UUID;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;


public interface DocumentChunkRepository extends JpaRepository<DocumentChunk,UUID>{
    List<DocumentChunk> findByDocumentIdOrderByChunkIndex(
        UUID documentId
    );

    long countByDocumentId(UUID documentId);


    @Transactional
    @Modifying
    @org.springframework.data.jpa.repository.Query("""
            delete from DocumentChunk c
            where c.documentId = :documentId
            """)
    void deleteByDocumentId(@Param("documentId")UUID documentId);
    
}
