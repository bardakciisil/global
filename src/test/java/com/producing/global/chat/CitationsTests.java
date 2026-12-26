package com.producing.global.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.producing.global.chat.dto.Citation;

class CitationsTests {

    private final List<Citation> sources = IntStream.rangeClosed(1, 4)
            .mapToObj(i -> new Citation(i, UUID.randomUUID(), "a.pdf", i, "text")).toList();

    @Test
    void keepsOnlyReferencedSources() {
        assertEquals(List.of(1, 3, 4), used("First [1]. Second [3, 4]. Again [1]."));
    }

    @Test
    void ignoresUnknownNumbersAndOtherBrackets() {
        assertEquals(List.of(), used("See [9], [note] and [2024]."));
    }

    private List<Integer> used(String answer) {
        return Citations.usedIn(answer, sources).stream().map(Citation::index).toList();
    }

}
