package com.bagu.question;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public class QuestionDtos {
    public record CategoryStats(
            Long id,
            String name,
            Integer sortOrder,
            long totalCount,
            long masteredCount,
            long vagueCount,
            long unknownCount,
            long unpracticedCount
    ) {}

    public record QuestionSummary(
            Long id,
            Long categoryId,
            String categoryName,
            String title,
            String masteryStatus,
            Integer sortOrder
    ) {}

    public record QuestionDetail(
            Long id,
            Long categoryId,
            String categoryName,
            String title,
            String answerMarkdown,
            String sourceFile,
            String masteryStatus,
            Integer sortOrder
    ) {}

    public record QuestionListResponse(
            List<QuestionSummary> items,
            long total
    ) {}

    public record MasteryUpdateRequest(
            @NotBlank(message = "掌握度不能为空")
            String masteryStatus
    ) {}

    public record CategoryRequest(
            @NotBlank(message = "分类名称不能为空")
            String name,
            Integer sortOrder
    ) {}

    public record AdminQuestionRequest(
            @NotNull(message = "分类不能为空")
            Long categoryId,
            @NotBlank(message = "题目标题不能为空")
            String title,
            @NotBlank(message = "参考答案不能为空")
            String answerMarkdown,
            String sourceFile,
            Integer sortOrder
    ) {}
}
