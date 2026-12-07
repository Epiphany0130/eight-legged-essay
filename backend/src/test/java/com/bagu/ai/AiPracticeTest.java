package com.bagu.ai;

import com.bagu.auth.AuthDtos;
import com.bagu.config.AppProperties;
import com.bagu.question.QuestionDtos;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AiPracticeTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AiRateLimiter rateLimiter;

    @Autowired
    private AppProperties properties;

    @MockitoBean
    private MimoClient mimoClient;

    @BeforeEach
    void setUp() {
        rateLimiter.resetForTest();
        properties.getAi().setGlobalPerDay(50);
        properties.getAi().setPerUserPerDay(20);
        properties.getAi().setPerUserPerMinute(5);
    }

    private String loginAdmin() throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthDtos.LoginRequest("admin", "AdminPassword123!"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).path("data").path("token").asText();
    }

    private String registerUser(String username) throws Exception {
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthDtos.RegisterRequest(username, "Pass1234!", "test-invite"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).path("data").path("token").asText();
    }

    private long seedQuestion(String adminToken, String catName, String title) throws Exception {
        String catResp = mockMvc.perform(post("/api/admin/categories")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new QuestionDtos.CategoryRequest(catName, 1))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long catId = objectMapper.readTree(catResp).path("data").path("id").asLong();

        String qResp = mockMvc.perform(post("/api/admin/questions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new QuestionDtos.AdminQuestionRequest(
                                catId, title, "Redis 持久化包括 RDB 快照和 AOF 日志，4.0 后支持混合持久化。", "redis.pdf", 1))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(qResp).path("data").path("id").asLong();
    }

    @Test
    void scoreThresholdsMapToMasteryForFastInternshipPrep() {
        assertThat(PracticeEvaluationService.resolveMastery(null, 60)).isEqualTo("MASTERED");
        assertThat(PracticeEvaluationService.resolveMastery(null, 75)).isEqualTo("MASTERED");
        assertThat(PracticeEvaluationService.resolveMastery(null, 59)).isEqualTo("VAGUE");
        assertThat(PracticeEvaluationService.resolveMastery(null, 35)).isEqualTo("VAGUE");
        assertThat(PracticeEvaluationService.resolveMastery(null, 34)).isEqualTo("UNKNOWN");
    }

    @Test
    void evaluateSavesAttemptAndTutorStreamsSseReply() throws Exception {
        String adminToken = loginAdmin();
        String userToken = registerUser("ai_user_1");
        long qId = seedQuestion(adminToken, "Redis 持久化", "Redis 持久化方式有哪些？");

        when(mimoClient.chatCompletion(anyList(), anyInt())).thenReturn("""
                {"score":85,"suggestedMastery":"MASTERED","correctedAnswer":"有 RDB 和 AOF 两种持久化方式。","summary":"要点基本覆盖，可以补充混合持久化。","coveredPoints":["RDB","AOF"],"missingPoints":["混合持久化"],"suggestions":["先总后分回答"]}
                """);

        mockMvc.perform(post("/api/questions/" + qId + "/evaluate")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.EvaluateRequest("有阿DB和AO F两种。", "VOICE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.score").value(85))
                .andExpect(jsonPath("$.data.updatedMasteryStatus").value("MASTERED"))
                .andExpect(jsonPath("$.data.feedback.correctedAnswer").value("有 RDB 和 AOF 两种持久化方式。"))
                .andExpect(jsonPath("$.data.inputMode").value("VOICE"))
                .andExpect(jsonPath("$.data.feedback.coveredPoints[0]").value("RDB"));

        // Verify quota endpoint reflects 1 consumed credit (and does not consume credits itself)
        mockMvc.perform(get("/api/ai/quota")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dailyLimit").value(20))
                .andExpect(jsonPath("$.data.usedToday").value(1))
                .andExpect(jsonPath("$.data.remainingToday").value(19));

        // Verify mastery was automatically persisted to MASTERED
        mockMvc.perform(get("/api/questions/" + qId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.masteryStatus").value("MASTERED"));

        // History endpoint returns saved attempt
        mockMvc.perform(get("/api/questions/" + qId + "/attempts")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].score").value(85));

        // SSE Tutor streaming
        doAnswer(inv -> {
            Consumer<String> onDelta = inv.getArgument(2);
            onDelta.accept("我们先从 RDB 说起，");
            onDelta.accept("你知道它是怎么触发快照的吗？");
            return null;
        }).when(mimoClient).streamChatCompletion(anyList(), anyInt(), any());

        MvcResult asyncResult = mockMvc.perform(post("/api/questions/" + qId + "/tutor/chat")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.TutorChatRequest("我不太懂持久化"))))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(asyncResult))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("我们先从 RDB 说起")));

        // Verify tutor messages persisted
        mockMvc.perform(get("/api/questions/" + qId + "/tutor/messages")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));
    }

    @Test
    void exhaustedAiQuotaBlocksOnlyAiEndpointsAndNeverNormalStudy() throws Exception {
        String adminToken = loginAdmin();
        String userToken = registerUser("ai_user_quota");
        long qId = seedQuestion(adminToken, "MySQL 索引", "B+ 树和 B 树的区别？");

        // Exhaust global daily AI quota
        properties.getAi().setGlobalPerDay(0);

        // AI evaluate is blocked with 429
        mockMvc.perform(post("/api/questions/" + qId + "/evaluate")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.EvaluateRequest("叶子节点存数据", "TEXT"))))
                .andExpect(status().isTooManyRequests());

        // AI tutor chat is blocked with 429
        mockMvc.perform(post("/api/questions/" + qId + "/tutor/chat")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AiDtos.TutorChatRequest("教我"))))
                .andExpect(status().isTooManyRequests());

        // Non-AI endpoints remain 100% functional
        mockMvc.perform(get("/api/questions/" + qId).header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.answerMarkdown").isNotEmpty());

        mockMvc.perform(get("/api/questions/next").header("Authorization", "Bearer " + userToken).param("mode", "RANDOM"))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/questions/" + qId + "/mastery")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new QuestionDtos.MasteryUpdateRequest("VAGUE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.masteryStatus").value("VAGUE"));

        mockMvc.perform(get("/api/questions/" + qId + "/attempts").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk());

        verifyNoInteractions(mimoClient);
    }
}
