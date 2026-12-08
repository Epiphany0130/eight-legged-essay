package com.bagu.user;

import com.bagu.ai.AiRateLimiter;
import com.bagu.auth.AuthDtos;
import com.bagu.config.AppProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminUserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AiRateLimiter rateLimiter;

    @Autowired
    private AppProperties properties;

    @BeforeEach
    void reset() {
        rateLimiter.resetForTest();
        properties.getAi().setGlobalPerDay(50);
        properties.getAi().setPerUserPerDay(20);
        properties.getAi().setPerUserPerMinute(10);
    }

    @Test
    void adminCanListUsersTopUpCreditsAndDisableUser() throws Exception {
        String adminResp = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthDtos.LoginRequest("admin", "AdminPassword123!"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String adminToken = objectMapper.readTree(adminResp).path("data").path("token").asText();

        String regResp = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthDtos.RegisterRequest("credit_student", "Pass1234!", "test-invite"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long studentId = objectMapper.readTree(regResp).path("data").path("user").path("id").asLong();
        String studentToken = objectMapper.readTree(regResp).path("data").path("token").asText();

        // Admin tops up +30 bonus credits
        mockMvc.perform(post("/api/admin/users/" + studentId + "/credits")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\": 30}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bonusCredits").value(30));

        // Student sees bonusCredits reflected in /api/ai/quota
        mockMvc.perform(get("/api/ai/quota").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bonusCredits").value(30))
                .andExpect(jsonPath("$.data.remainingToday").value(50));

        // Admin disables student -> student login rejected with 403
        mockMvc.perform(put("/api/admin/users/" + studentId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthDtos.LoginRequest("credit_student", "Pass1234!"))))
                .andExpect(status().isForbidden());
    }
}
