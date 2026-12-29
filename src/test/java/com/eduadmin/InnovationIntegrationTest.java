package com.eduadmin;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InnovationIntegrationTest {
    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper mapper;

    private String login(String username, String password) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).path("data").path("token").asText();
    }

    @Test
    void studentCanGetExplainableRecommendationProfileAndOfflineAdvice() throws Exception {
        String token = login("student01", "123456");
        mockMvc.perform(get("/api/innovation/profile").param("studentId", "1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.gpa").isNumber())
                .andExpect(jsonPath("$.data.radar.values.length()").value(5));

        String admin = login("admin", "admin123");
        mockMvc.perform(post("/api/courses").header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"courseCode\":\"CS199\",\"name\":\"软件工程实践\",\"teacherId\":1,\"credits\":2,\"hours\":32,\"capacity\":30,\"semester\":\"2026-2027-1\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));

        String recommendBody = mockMvc.perform(get("/api/innovation/recommend").param("studentId", "1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data[0].reasons.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)))
                .andReturn().getResponse().getContentAsString();
        JsonNode recommend = mapper.readTree(recommendBody);
        assertThat(recommend.path("data").get(0).path("matchScore").asInt()).isBetween(0, 100);

        mockMvc.perform(post("/api/innovation/advice")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":1,\"question\":\"我需要重修哪些课程？\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.degraded").value(true))
                .andExpect(jsonPath("$.data.answer").isString());
    }

    @Test
    void studentCannotReadAnotherStudentsProfile() throws Exception {
        String token = login("student01", "123456");
        mockMvc.perform(get("/api/innovation/profile").param("studentId", "2")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
    }
}
