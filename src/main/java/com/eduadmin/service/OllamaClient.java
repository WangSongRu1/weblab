package com.eduadmin.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 本地大模型客户端（Ollama）。
 *
 * <p>调用本机 Ollama 的 /api/chat 接口，默认模型 qwen2.5:0.5b（约 0.4GB，适合 4GB 显存 / 纯 CPU 环境）。
 * 完全离线、无需 API Key；超时或连接失败返回 null，由调用方自动降级为离线规则引擎。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OllamaClient {

    private final ObjectMapper objectMapper;

    @Value("${eduadmin.ai.enabled:true}")
    private boolean enabled;

    @Value("${eduadmin.ai.base-url:http://localhost:11434}")
    private String baseUrl;

    @Value("${eduadmin.ai.model:qwen2.5:0.5b}")
    private String model;

    @Value("${eduadmin.ai.timeout-seconds:25}")
    private int timeoutSeconds;

    public boolean isEnabled() {
        return enabled;
    }

    public String modelName() {
        return model;
    }

    /**
     * 调用本地模型生成回答。
     *
     * @return 模型输出文本；未启用、超时或异常时返回 null（调用方负责降级）
     */
    public String chat(String systemPrompt, String userPrompt) {
        if (!enabled || baseUrl == null || baseUrl.isBlank()) {
            return null;
        }
        long start = System.currentTimeMillis();
        try {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(Duration.ofSeconds(2));
            factory.setReadTimeout(Duration.ofSeconds(Math.max(3, timeoutSeconds)));
            RestClient client = RestClient.builder()
                    .baseUrl(baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl)
                    .requestFactory(factory)
                    .build();

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", model);
            payload.put("stream", false);
            payload.put("messages", List.of(
                    Map.of("role", "system", "content", systemPrompt),
                    Map.of("role", "user", "content", userPrompt)));
            payload.put("options", Map.of("temperature", 0.3, "num_predict", 220));

            String raw = client.post()
                    .uri("/api/chat")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(String.class);
            if (raw == null || raw.isBlank()) {
                return null;
            }
            JsonNode content = objectMapper.readTree(raw).path("message").path("content");
            String answer = content.isMissingNode() || content.isNull() ? null : content.asText();
            if (answer == null || answer.isBlank()) {
                return null;
            }
            log.info("Ollama({}) 生成完成，耗时 {} ms", model, System.currentTimeMillis() - start);
            return answer.trim();
        } catch (Exception e) {
            log.warn("本地模型调用失败，回退离线规则引擎：{}（耗时 {} ms）",
                    e.getMessage(), System.currentTimeMillis() - start);
            return null;
        }
    }
}
