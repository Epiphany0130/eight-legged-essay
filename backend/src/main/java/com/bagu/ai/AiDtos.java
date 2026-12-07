package com.bagu.ai;

import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;
import java.util.List;

public class AiDtos {
    public record EvaluateRequest(
            @NotBlank(message = "请先输入或口述你的回答")
            String answer,
            String inputMode
    ) {}

    public record EvaluationFeedback(
            int score,
            String summary,
            String correctedAnswer,
            String suggestedMastery,
            List<String> coveredPoints,
            List<String> missingPoints,
            List<String> suggestions
    ) {}

    public record AttemptResponse(
            Long id,
            Long questionId,
            String userAnswer,
            String inputMode,
            int score,
            String updatedMasteryStatus,
            EvaluationFeedback feedback,
            LocalDateTime createdAt
    ) {}

    public record TutorChatRequest(
            String message
    ) {}

    public record TutorMessageDto(
            Long id,
            String role,
            String content,
            LocalDateTime createdAt
    ) {}
}
