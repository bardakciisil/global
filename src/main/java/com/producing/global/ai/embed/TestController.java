package com.producing.global.ai.embed;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.producing.global.common.ApiResponse;

import org.springframework.ai.embedding.EmbeddingModel;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/test")
public class TestController {

    private final EmbeddingModel embeddingModel;

    @GetMapping("/embedding")
    public ApiResponse<?> createEmbedding(
        @RequestParam(required=true) String text
    ){
        return ApiResponse.ok(
            embeddingModel.embed(text)

        );
    }
}
