package com.bagu.question;

import com.bagu.auth.AuthDtos;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class QuestionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String loginAs(String username, String password) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthDtos.LoginRequest(username, password))))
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

    @Test
    void adminCrudAndUserDrawAndMasteryIsolation() throws Exception {
        String adminToken = loginAs("admin", "AdminPassword123!");
        String user1Token = registerUser("q_user_1");
        String user2Token = registerUser("q_user_2");

        // Admin creates category
        String catResp = mockMvc.perform(post("/api/admin/categories")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new QuestionDtos.CategoryRequest("Java 并发", 1))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long catId = objectMapper.readTree(catResp).path("data").path("id").asLong();

        // Admin creates two questions
        String q1Resp = mockMvc.perform(post("/api/admin/questions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new QuestionDtos.AdminQuestionRequest(
                                catId, "synchronized 和 ReentrantLock 的区别？", "底层实现、公平锁、可中断等。", "test.pdf", 1))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long q1Id = objectMapper.readTree(q1Resp).path("data").path("id").asLong();

        String q2Resp = mockMvc.perform(post("/api/admin/questions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new QuestionDtos.AdminQuestionRequest(
                                catId, "volatile 的作用是什么？", "保证可见性与禁止指令重排。", "test.pdf", 2))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long q2Id = objectMapper.readTree(q2Resp).path("data").path("id").asLong();

        // User 1 updates mastery on q1 -> MASTERED
        mockMvc.perform(put("/api/questions/" + q1Id + "/mastery")
                        .header("Authorization", "Bearer " + user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new QuestionDtos.MasteryUpdateRequest("MASTERED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.masteryStatus").value("MASTERED"));

        // User 2 still sees q1 as UNPRACTICED (per-user isolation)
        mockMvc.perform(get("/api/questions/" + q1Id)
                        .header("Authorization", "Bearer " + user2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.masteryStatus").value("UNPRACTICED"));

        // Sequential draw from q1 moves to q2
        mockMvc.perform(get("/api/questions/next")
                        .header("Authorization", "Bearer " + user1Token)
                        .param("categoryId", String.valueOf(catId))
                        .param("mode", "SEQUENTIAL")
                        .param("currentQuestionId", String.valueOf(q1Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(q2Id));

        // Random draw avoiding q1 returns q2
        String randResp = mockMvc.perform(get("/api/questions/next")
                        .header("Authorization", "Bearer " + user1Token)
                        .param("categoryId", String.valueOf(catId))
                        .param("mode", "RANDOM")
                        .param("currentQuestionId", String.valueOf(q1Id)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(objectMapper.readTree(randResp).path("data").path("id").asLong()).isEqualTo(q2Id);

        // Filtering by UNPRACTICED for user1 returns only q2
        mockMvc.perform(get("/api/questions")
                        .header("Authorization", "Bearer " + user1Token)
                        .param("categoryId", String.valueOf(catId))
                        .param("masteryStatus", "UNPRACTICED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(q2Id));
    }
}
