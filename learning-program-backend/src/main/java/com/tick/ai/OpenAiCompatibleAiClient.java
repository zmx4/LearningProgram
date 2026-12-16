package com.tick.ai;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.tick.exception.AiUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.regex.Pattern;

/**
 * 基于 OpenAI 兼容 /chat/completions 协议的模型客户端。
 * 同时兼容 OpenAI、DeepSeek、通义千问兼容模式、Ollama 等提供该协议的服务。
 */
@Slf4j
@Component
public class OpenAiCompatibleAiClient implements AiClient {

    private static final int ERROR_BODY_LOG_LIMIT = 300;
    private static final int ERROR_DETAIL_LIMIT = 160;
    /** 容错手写地址时常见的 "http://host/:port" 笔误 */
    private static final Pattern SLASH_BEFORE_PORT = Pattern.compile("^(https?://[^/]+)/:(\\d+)");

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

        String endpoint = resolveEndpoint(baseUrl);
        URI uri;
        try {
            uri = URI.create(endpoint);
        } catch (IllegalArgumentException exception) {
            log.warn("AI 服务地址格式不正确：baseUrl={}", baseUrl);
            throw new AiUnavailableException("AI 服务地址格式不正确，请检查 AI_BASE_URL 配置");
        }
        if (uri.getHost() == null) {
            log.warn("AI 服务地址缺少主机名：baseUrl={}", baseUrl);
            throw new AiUnavailableException("AI 服务地址格式不正确，请检查 AI_BASE_URL 配置");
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

        HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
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
            throw new AiUnavailableException("AI 服务响应超时（超过 " + Math.max(1, properties.getTimeoutSeconds())
                    + " 秒），请稍后重试");
        } catch (IOException exception) {
            log.warn("AI 服务调用失败：endpoint={}, error={}", endpoint, exception.toString());
            throw new AiUnavailableException(connectionFailureMessage(exception));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiUnavailableException("AI 服务调用被中断，请重试");
        }

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            log.warn("AI 服务返回异常状态：status={}, body={}", response.statusCode(),
                    abbreviate(response.body(), ERROR_BODY_LOG_LIMIT));
            throw new AiUnavailableException(httpFailureMessage(response.statusCode(), response.body()));
        }

        String content = extractContent(response.body());
        if (!StringUtils.hasText(content)) {
            throw new AiUnavailableException("AI 服务返回内容为空，请重试");
        }
        return content;
    }

    /**
     * 将配置的 base URL 解析为实际的 chat/completions 接口地址。
     * 既接受基础地址（http://host:8090/v1），也接受完整接口地址（http://host:8090/v1/chat/completions），
     * 避免重复拼接路径；同时容错 "http://host/:9000" 这类手写笔误。
     */
    static String resolveEndpoint(String baseUrl) {
        String normalized = baseUrl == null ? "" : baseUrl.trim();
        normalized = SLASH_BEFORE_PORT.matcher(normalized).replaceFirst("$1:$2");
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        if (normalized.endsWith("/chat/completions")) {
            return normalized;
        }
        return normalized + "/chat/completions";
    }

    private String httpFailureMessage(int status, String responseBody) {
        String detail = abbreviate(upstreamErrorDetail(responseBody), ERROR_DETAIL_LIMIT);
        if (!detail.isEmpty()) {
            return "AI 服务调用失败（HTTP " + status + "）：" + detail;
        }
        String hint = switch (status) {
            case 401, 403 -> "，请检查 AI_API_KEY 是否有权限";
            case 404 -> "，请检查 AI_BASE_URL 路径是否正确";
            case 429 -> "，模型服务限流，请稍后重试";
            default -> "";
        };
        return "AI 服务调用失败（HTTP " + status + "）" + hint;
    }

    private String upstreamErrorDetail(String responseBody) {
        if (!StringUtils.hasText(responseBody)) {
            return "";
        }
        String trimmed = responseBody.trim();
        try {
            JSONObject root = JSON.parseObject(trimmed);
            if (root != null) {
                Object error = root.get("error");
                if (error instanceof JSONObject errorObject) {
                    String message = firstText(errorObject, "message", "detail", "msg", "code");
                    if (!message.isEmpty()) {
                        return message;
                    }
                } else if (error instanceof String errorText && StringUtils.hasText(errorText)) {
                    return errorText.trim();
                }
                String message = firstText(root, "message", "detail", "msg", "error_description");
                if (!message.isEmpty()) {
                    return message;
                }
            }
        } catch (RuntimeException ignored) {
            // 非 JSON 错误体（例如网关返回的纯文本）直接作为错误说明
        }
        if (trimmed.startsWith("<")) {
            return "";
        }
        return trimmed;
    }

    private String firstText(JSONObject object, String... keys) {
        for (String key : keys) {
            String value = object.getString(key);
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private String connectionFailureMessage(IOException exception) {
        Throwable cause = exception;
        while (cause != null) {
            if (cause instanceof UnknownHostException) {
                return "无法解析 AI 服务地址，请检查 AI_BASE_URL 配置";
            }
            if (cause instanceof ConnectException) {
                return "无法连接 AI 服务（连接被拒绝或超时），请检查 AI_BASE_URL 与模型服务是否已启动";
            }
            cause = cause.getCause();
        }
        return "AI 服务调用失败，请检查网络或模型服务配置";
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
        String oneLine = text.replaceAll("\\s+", " ").trim();
        return oneLine.length() <= limit ? oneLine : oneLine.substring(0, limit) + "…";
    }
}
