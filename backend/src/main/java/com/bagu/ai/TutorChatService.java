package com.bagu.ai;

import com.bagu.common.ApiException;
import com.bagu.question.QuestionEntity;
import com.bagu.question.QuestionMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class TutorChatService {
    private static final int MAX_HISTORY_MESSAGES = 10;
    private static final int MAX_REF_CHARS = 2400;

    private final QuestionMapper questionMapper;
    private final TutorMessageMapper tutorMessageMapper;
    private final MimoClient mimoClient;
    private final AiRateLimiter rateLimiter;
    private final ExecutorService streamExecutor = Executors.newCachedThreadPool();

    public TutorChatService(
            QuestionMapper questionMapper,
            TutorMessageMapper tutorMessageMapper,
            MimoClient mimoClient,
            AiRateLimiter rateLimiter
    ) {
        this.questionMapper = questionMapper;
        this.tutorMessageMapper = tutorMessageMapper;
        this.mimoClient = mimoClient;
        this.rateLimiter = rateLimiter;
    }

    public List<AiDtos.TutorMessageDto> listMessages(Long userId, Long questionId) {
        return tutorMessageMapper.selectList(
                new LambdaQueryWrapper<TutorMessageEntity>()
                        .eq(TutorMessageEntity::getUserId, userId)
                        .eq(TutorMessageEntity::getQuestionId, questionId)
                        .orderByAsc(TutorMessageEntity::getId)
        ).stream().map(m -> new AiDtos.TutorMessageDto(m.getId(), m.getRole(), m.getContent(), m.getCreatedAt())).toList();
    }

    public void resetSession(Long userId, Long questionId) {
        tutorMessageMapper.delete(
                new LambdaQueryWrapper<TutorMessageEntity>()
                        .eq(TutorMessageEntity::getUserId, userId)
                        .eq(TutorMessageEntity::getQuestionId, questionId)
        );
    }

    public SseEmitter startStreamChat(Long userId, Long questionId, String userMessage) {
        QuestionEntity question = questionMapper.selectById(questionId);
        if (question == null) {
            throw ApiException.notFound("题目不存在");
        }
        rateLimiter.checkAndConsume(userId);

        if (userMessage != null && !userMessage.isBlank()) {
            saveMessage(userId, questionId, "USER", userMessage.trim());
        }

        List<MimoClient.ChatMessage> promptMessages = buildPromptMessages(userId, question);
        SseEmitter emitter = new SseEmitter(120_000L);

        streamExecutor.submit(() -> {
            StringBuilder fullReply = new StringBuilder();
            try {
                mimoClient.streamChatCompletion(promptMessages, 600, delta -> {
                    fullReply.append(delta);
                    try {
                        emitter.send(SseEmitter.event().name("delta").data(Map.of("content", delta)));
                    } catch (Exception ignored) {
                    }
                });
                String replyText = fullReply.toString().trim();
                if (!replyText.isEmpty()) {
                    saveMessage(userId, questionId, "ASSISTANT", replyText);
                }
                emitter.send(SseEmitter.event().name("done").data(Map.of("content", replyText)));
                emitter.complete();
            } catch (Exception e) {
                try {
                    emitter.send(SseEmitter.event().name("error").data(Map.of("message", e.getMessage() != null ? e.getMessage() : "对话中断")));
                } catch (Exception ignored) {
                }
                emitter.complete();
            }
        });
        return emitter;
    }

    List<MimoClient.ChatMessage> buildPromptMessages(Long userId, QuestionEntity question) {
        String ref = PracticeEvaluationService.truncate(
                PracticeEvaluationService.stripImages(question.getAnswerMarkdown()), MAX_REF_CHARS
        );
        String systemPrompt = """
                你是耐心且严谨的 Java 后端面试导师，采用苏格拉底式对话一步步教会学生掌握这道八股文。
                规则：
                1. 不要一次性把标准答案全贴出来；每次只讲清 1 个小点，并抛出 1 个简短引导问题让学生思考回答。
                2. 学生的回复可能来自浏览器语音转文字，经常有同音字或中英文技术术语识别错误，请结合上下文与发音智能理解学生真实意思并自然纠偏，不要抓住识别错字不放。
                3. 学生理解偏差时温和纠偏并给提示；当学生核心要点都答出来时，给出一段可直接用于面试的精炼口述模板并祝贺掌握。
                4. 回复保持口语化、精炼（每次尽量不超过 180 字）。
                【当前题目】%s
                【参考知识要点】
                %s
                """.formatted(question.getTitle(), ref);

        List<MimoClient.ChatMessage> result = new ArrayList<>();
        result.add(new MimoClient.ChatMessage("system", systemPrompt));

        List<TutorMessageEntity> history = tutorMessageMapper.selectList(
                new LambdaQueryWrapper<TutorMessageEntity>()
                        .eq(TutorMessageEntity::getUserId, userId)
                        .eq(TutorMessageEntity::getQuestionId, question.getId())
                        .orderByAsc(TutorMessageEntity::getId)
        );
        int start = Math.max(0, history.size() - MAX_HISTORY_MESSAGES);
        for (int i = start; i < history.size(); i++) {
            TutorMessageEntity m = history.get(i);
            String role = "ASSISTANT".equalsIgnoreCase(m.getRole()) ? "assistant" : "user";
            result.add(new MimoClient.ChatMessage(role, m.getContent()));
        }
        if (history.isEmpty()) {
            result.add(new MimoClient.ChatMessage("user", "请开始引导我学习这道题。"));
        }
        return result;
    }

    private void saveMessage(Long userId, Long questionId, String role, String content) {
        TutorMessageEntity entity = new TutorMessageEntity();
        entity.setUserId(userId);
        entity.setQuestionId(questionId);
        entity.setRole(role);
        entity.setContent(content);
        entity.setCreatedAt(LocalDateTime.now());
        tutorMessageMapper.insert(entity);
    }
}
