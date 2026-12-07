package com.bagu.ai;

import com.bagu.common.ApiException;
import com.bagu.question.QuestionEntity;
import com.bagu.question.QuestionMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class PracticeEvaluationService {
    private static final int MAX_REF_CHARS = 3000;

    private final QuestionMapper questionMapper;
    private final PracticeAttemptMapper attemptMapper;
    private final MimoClient mimoClient;
    private final AiRateLimiter rateLimiter;
    private final ObjectMapper objectMapper;

    public PracticeEvaluationService(
            QuestionMapper questionMapper,
            PracticeAttemptMapper attemptMapper,
            MimoClient mimoClient,
            AiRateLimiter rateLimiter,
            ObjectMapper objectMapper
    ) {
        this.questionMapper = questionMapper;
        this.attemptMapper = attemptMapper;
        this.mimoClient = mimoClient;
        this.rateLimiter = rateLimiter;
        this.objectMapper = objectMapper;
    }

    public AiDtos.AttemptResponse evaluate(Long userId, Long questionId, AiDtos.EvaluateRequest req) {
        QuestionEntity question = questionMapper.selectById(questionId);
        if (question == null) {
            throw ApiException.notFound("题目不存在");
        }
        rateLimiter.checkAndConsume(userId);

        String ref = truncate(stripImages(question.getAnswerMarkdown()), MAX_REF_CHARS);
        String systemPrompt = """
                你是严苛但友善的 Java 后端面试官。请结合参考答案，点评候选人的口述/文字回答。
                只输出合法 JSON，不要包含 Markdown 代码块或额外文字，字段如下：
                {"score":0-100整数,"summary":"2句以内总评","coveredPoints":["答对的要点"],"missingPoints":["遗漏或有误的点"],"suggestions":["面试表达与结构调整建议"]}
                """;
        String userPrompt = "【题目】" + question.getTitle()
                + "\n【参考答案要点】\n" + ref
                + "\n【候选人回答】\n" + truncate(req.answer(), 2000);

        String raw = mimoClient.chatCompletion(
                List.of(
                        new MimoClient.ChatMessage("system", systemPrompt),
                        new MimoClient.ChatMessage("user", userPrompt)
                ),
                800
        );

        AiDtos.EvaluationFeedback feedback = parseFeedback(raw);
        String mode = "VOICE".equalsIgnoreCase(req.inputMode()) ? "VOICE" : "TEXT";

        PracticeAttemptEntity entity = new PracticeAttemptEntity();
        entity.setUserId(userId);
        entity.setQuestionId(questionId);
        entity.setUserAnswer(req.answer().trim());
        entity.setInputMode(mode);
        entity.setAiScore(feedback.score());
        try {
            entity.setAiFeedbackJson(objectMapper.writeValueAsString(feedback));
        } catch (Exception e) {
            entity.setAiFeedbackJson("{}");
        }
        entity.setCreatedAt(LocalDateTime.now());
        attemptMapper.insert(entity);

        return new AiDtos.AttemptResponse(
                entity.getId(), questionId, entity.getUserAnswer(), mode,
                feedback.score(), feedback, entity.getCreatedAt()
        );
    }

    public List<AiDtos.AttemptResponse> listAttempts(Long userId, Long questionId) {
        List<PracticeAttemptEntity> rows = attemptMapper.selectList(
                new LambdaQueryWrapper<PracticeAttemptEntity>()
                        .eq(PracticeAttemptEntity::getUserId, userId)
                        .eq(PracticeAttemptEntity::getQuestionId, questionId)
                        .orderByDesc(PracticeAttemptEntity::getCreatedAt, PracticeAttemptEntity::getId)
                        .last("LIMIT 20")
        );
        return rows.stream().map(r -> {
            AiDtos.EvaluationFeedback fb = parseFeedback(r.getAiFeedbackJson());
            return new AiDtos.AttemptResponse(
                    r.getId(), r.getQuestionId(), r.getUserAnswer(),
                    r.getInputMode(), r.getAiScore() != null ? r.getAiScore() : fb.score(),
                    fb, r.getCreatedAt()
            );
        }).toList();
    }

    AiDtos.EvaluationFeedback parseFeedback(String raw) {
        if (raw == null || raw.isBlank()) {
            return new AiDtos.EvaluationFeedback(60, "AI 未返回结构化点评", List.of(), List.of(), List.of());
        }
        String cleaned = raw.trim();
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceFirst("^```(?:json)?\\s*", "").replaceFirst("\\s*```$", "").trim();
        }
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        if (start >= 0 && end > start) {
            cleaned = cleaned.substring(start, end + 1);
        }
        try {
            JsonNode node = objectMapper.readTree(cleaned);
            int score = Math.max(0, Math.min(100, node.path("score").asInt(60)));
            String summary = node.path("summary").asText("已生成点评");
            return new AiDtos.EvaluationFeedback(
                    score,
                    summary,
                    readStringList(node.path("coveredPoints")),
                    readStringList(node.path("missingPoints")),
                    readStringList(node.path("suggestions"))
            );
        } catch (Exception e) {
            return new AiDtos.EvaluationFeedback(60, truncate(raw.trim(), 300), List.of(), List.of(), List.of());
        }
    }

    private List<String> readStringList(JsonNode arr) {
        List<String> list = new ArrayList<>();
        if (arr != null && arr.isArray()) {
            for (JsonNode n : arr) {
                if (n.isTextual() && !n.asText().isBlank()) {
                    list.add(n.asText().trim());
                }
            }
        }
        return list;
    }

    static String stripImages(String md) {
        if (md == null) return "";
        return md.replaceAll("!\\[[^\\]]*]\\([^)]*\\)", "").trim();
    }

    static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
