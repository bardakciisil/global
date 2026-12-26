package com.producing.global.ai.chunk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.producing.global.ai.token.TokenCounter;

class PdfChunkerTests {

    private final PdfChunker chunker = new PdfChunker(new TokenCounter());

    @Test
    void returnsNothingForBlankText() {
        assertTrue(chunker.chunk(" \f ").isEmpty());
    }

    @Test
    void numbersPagesAndCountsBlankOnes() {
        List<Chunk> chunks = chunker.chunk("First page.\f\fThird page.");

        assertEquals(List.of(1, 3), chunks.stream().map(Chunk::pageNumber).toList());
    }

    @Test
    void positionsPointAtTheOriginalText() {
        String text = "The quick brown fox jumps over the lazy dog.\r\nNext line here\r\n".repeat(200);

        List<Chunk> chunks = chunker.chunk(text);

        assertTrue(chunks.size() > 1);
        for (Chunk chunk : chunks) {
            assertEquals(chunk.content(), text.substring(chunk.charStart(), chunk.charEnd()));
        }
    }

}
