package com.bagu.pdf;

import com.bagu.common.ApiResponse;
import com.bagu.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin/pdfs")
public class AdminPdfController {
    private final PdfImportService importService;

    public AdminPdfController(PdfImportService importService) {
        this.importService = importService;
    }

    @PostMapping("/parse")
    public ApiResponse<PdfDtos.DraftResponse> parse(
            @AuthenticationPrincipal UserPrincipal admin,
            @RequestParam("file") MultipartFile file
    ) {
        return ApiResponse.ok(importService.submitPdf(admin.id(), file));
    }

    @GetMapping("/{draftId}")
    public ApiResponse<PdfDtos.DraftResponse> getDraft(@PathVariable String draftId) {
        return ApiResponse.ok(importService.getDraft(draftId));
    }

    @PostMapping("/{draftId}/confirm")
    public ApiResponse<PdfDtos.ConfirmImportResponse> confirm(
            @PathVariable String draftId,
            @Valid @RequestBody PdfDtos.ConfirmImportRequest request
    ) {
        return ApiResponse.ok(importService.confirmDraft(draftId, request));
    }

    @DeleteMapping("/{draftId}")
    public ApiResponse<Void> discard(@PathVariable String draftId) {
        importService.discardDraft(draftId);
        return ApiResponse.ok();
    }
}
