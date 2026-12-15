package com.tick.ai;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.tick.exception.AiUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * 基于 OpenAI 兼容 /chat/completions 协议的模型客户端。
 * 同时兼容 OpenAI、DeepSeek、通义千问兼容模式、Ollama 等提供该协议的服务。
 */
@Slf4j
@Component
public class OpenAiCompatibleAiClient implements AiClient {

    private static final int ERROR_BODY_LOG_LIMIT = 300;

    private final AiProperties properties;
    private final HttpClient httpClient;

    public OpenAiCompatibleAiClient(AiProperties properties) {
        this.properties = properties;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.max(1, properties.getTimeoutSeconds())))
                .build();
    }

    @Override
    public String chat(String systemPrompt, String userPrompt) {
        if (!properties.isEnabled()) {
            throw new AiUnavailableException("AI 功能未启用，请在后端配置 learning.ai.enabled=true 及模型服务参数");
        }
        String baseUrl = properties.getBaseUrl() == null ? "" : properties.getBaseUrl().trim();
        String model = properties.getModel() == null ? "" : properties.getModel().trim();
        if (baseUrl.isEmpty() || model.isEmpty()) {
            throw new AiUnavailableException("AI 服务配置不完整，请检查 learning.ai.base-url 与 learning.ai.model");
        }

        JSONArray messages = new JSONArray();
        messages.add(message("system", systemPrompt));
        messages.add(message("user", userPrompt));

        JSONObject body = new JSONObject();
        body.put("model", model);
        body.put("messages", messages);
        body.put("temperature", properties.getTemperature());
        body.put("max_tokens", properties.getMaxTokens());
        body.put("stream", false);

        String endpoint = baseUrl.endsWith("/")
                ? baseUrl.substring(0, baseUrl.length() - 1) + "/chat/completions"
                : baseUrl + "/chat/completions";
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(endpoint))
                .timeout(Duration.ofSeconds(Math.max(1, properties.getTimeoutSeconds())))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toJSONString(), StandardCharsets.UTF_8));
        String apiKey = properties.getApiKey() == null ? "" : properties.getApiKey().trim();
        if (!apiKey.isEmpty()) {
            builder.header("Authorization", "Bearer " + apiKey);
        }

        HttpResponse<String> response;
        try {
            response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException exception) {
            log.warn("AI 服务响应超时：endpoint={}", endpoint);
            throw new AiUnavailableException("AI 服务响应超时，请稍后重试");
        } catch (IOException exception) {
            log.warn("AI 服务调用失败：endpoint={}, error={}", endpoint, exception.toString());
            throw new AiUnavailableException("AI 服务调用失败，请检查网络或模型服务配置");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiUnavailableException("AI 服务调用被中断，请重试");
        }

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            log.warn("AI 服务返回异常状态：status={}, body={}", response.statusCode(),
                    abbreviate(response.body(), ERROR_BODY_LOG_LIMIT));
            throw new AiUnavailableException("AI 服务调用失败（HTTP " + response.statusCode() + "）");
        }

        String content = extractContent(response.body());
        if (!StringUtils.hasText(content)) {
            throw new AiUnavailableException("AI 服务返回内容为空，请重试");
        }
        return content;
    }

    private JSONObject message(String role, String content) {
        JSONObject message = new JSONObject();
        message.put("role", role);
        message.put("content", content);
        return message;
    }

    private String extractContent(String responseBody) {
        try {
            JSONObject root = JSON.parseObject(responseBody);
            JSONArray choices = root == null ? null : root.getJSONArray("choices");
            if (choices == null || choices.isEmpty()) {
                return null;
            }
            JSONObject choice = choices.getJSONObject(0);
            JSONObject message = choice == null ? null : choice.getJSONObject("message");
            return message == null ? null : message.getString("content");
        } catch (RuntimeException exception) {
            log.warn("AI 服务返回体解析失败：error={}", exception.toString());
            throw new AiUnavailableException("AI 服务返回格式异常，请稍后重试");
        }
    }

    private String abbreviate(String text, int limit) {
        if (text == null) {
            return "";
        }
        return text.length() <= limit ? text : text.substring(0, limit) + "…";
    }
}
