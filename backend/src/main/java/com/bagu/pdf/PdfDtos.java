package com.bagu.pdf;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public class PdfDtos {
    public record ParsedQuestionItem(
            String categoryName,
            String title,
            String answerMarkdown
    ) {}

    public record ParseResult(
            List<ParsedQuestionItem> items,
            List<String> imageUrls
    ) {}

    public record DraftResponse(
            String draftId,
            String fileName,
            String status,
            String errorMessage,
            List<ParsedQuestionItem> items,
            int totalQuestions,
            int totalImages
    ) {}

    public record ConfirmImportRequest(
            @NotEmpty(message = "至少保留一道题目")
            List<ParsedQuestionItem> items,
            boolean overwriteDuplicates
    ) {}

    public record ConfirmImportResponse(
            int insertedCount,
            int updatedCount,
            int skippedCount,
            int cleanedImagesCount
    ) {}
}
