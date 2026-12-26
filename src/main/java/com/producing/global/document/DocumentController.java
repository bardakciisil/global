package com.producing.global.document;

import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.producing.global.common.ApiResponse;
import com.producing.global.document.dto.DocumentContentResponse;
import com.producing.global.document.dto.DocumentResponse;
import com.producing.global.document.dto.PageResponse;
import com.producing.global.document.storage.PresignedUrl;
import com.producing.global.security.CurrentUser;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;

    @PostMapping("/api/v1/workspaces/{wsId}/documents")
    public ApiResponse<DocumentResponse> upload(
            @CurrentUser UUID userId,
            @PathVariable UUID wsId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String displayName

    ) {
        Document doc = documentService.upload(wsId, userId, file, displayName);

        return ApiResponse.ok(
                DocumentResponse.from(doc));
    }

    @GetMapping("/api/v1/workspaces/{wsId}/documents")
    public ApiResponse<PageResponse<DocumentResponse>> list(
            @CurrentUser UUID userId,
            @PathVariable UUID wsId,
            @RequestParam(required = false) DocumentStatus status,
            @RequestParam(required = false) SourceType sourceType,
            @RequestParam(required = false) String q,
            Pageable pageable

    ) {
        var page = documentService.search(
                wsId, userId, status, sourceType, q, pageable).map(DocumentResponse::from);
        return ApiResponse.ok(
                PageResponse.of(page)

        );
    }

    @GetMapping("/api/v1/documents/{docId}")
    public ApiResponse<DocumentResponse> get(
            @CurrentUser UUID userId,
            @PathVariable UUID docId

    ) {

        Document doc = documentService.get(docId, userId);
        return ApiResponse.ok(
                DocumentResponse.from(doc)

        );
    }

    @GetMapping("/api/v1/documents/{docId}/content")
    public ApiResponse<DocumentContentResponse> content(
            @CurrentUser UUID userId,
            @PathVariable UUID docId,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "20000") int limit

    ) {
        return ApiResponse.ok(
                documentService.getContent(docId, userId, offset, limit));
    }

    @PostMapping("/api/v1/documents/{docId}/retry")
    public ApiResponse<DocumentResponse> retry(
            @CurrentUser UUID userId,
            @PathVariable UUID docId

    ) {
        Document doc = documentService.retry(docId, userId);
        return ApiResponse.ok(
                DocumentResponse.from(doc));
    }

    @DeleteMapping("/api/v1/documents/{docId}")
    public ApiResponse<Void> delete(
            @CurrentUser UUID userId,
            @PathVariable UUID docId

    ) {
        documentService.delete(docId, userId);
        return ApiResponse.ok();
    }

    @GetMapping("/api/v1/documents/{docId}/download")
    public ApiResponse<PresignedUrl> download(
            @CurrentUser UUID userId,
            @PathVariable UUID docId

    ) {
        return ApiResponse.ok(documentService.presignDownload(docId, userId));
    }

}
