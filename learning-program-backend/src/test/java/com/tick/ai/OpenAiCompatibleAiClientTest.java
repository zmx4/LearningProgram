package com.tick.ai;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.sun.net.httpserver.HttpServer;
import com.tick.exception.AiUnavailableException;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenAiCompatibleAiClientTest {

    @Test
    void chatFailsFastWhenDisabled() {
        AiProperties properties = new AiProperties();
        properties.setEnabled(false);
        OpenAiCompatibleAiClient client = new OpenAiCompatibleAiClient(properties);

        AiUnavailableException exception = assertThrows(AiUnavailableException.class,
                () -> client.chat("system", "user"));

        assertTrue(exception.getMessage().contains("未启用"));
    }

    @Test
    void chatSendsOpenAiCompatibleRequestAndReturnsMessageContent() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> requestBody = new AtomicReference<>();
        server.createContext("/v1/chat/completions", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"你好\"}}]}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        try {
            AiProperties properties = properties(server, "/v1");
            OpenAiCompatibleAiClient client = new OpenAiCompatibleAiClient(properties);

            String content = client.chat("你是助手", "打个招呼");

            assertEquals("你好", content);
            assertEquals("Bearer test-key", authorization.get());
            JSONObject body = JSON.parseObject(requestBody.get());
            assertEquals("demo-model", body.getString("model"));
            assertEquals(Boolean.FALSE, body.getBoolean("stream"));
            assertEquals("system", body.getJSONArray("messages").getJSONObject(0).getString("role"));
            assertEquals("user", body.getJSONArray("messages").getJSONObject(1).getString("role"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void chatMapsUpstreamErrorsToAiUnavailable() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            byte[] response = "{\"error\":{\"message\":\"invalid api key\"}}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(401, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        try {
            OpenAiCompatibleAiClient client = new OpenAiCompatibleAiClient(properties(server, "/v1"));

            AiUnavailableException exception = assertThrows(AiUnavailableException.class,
                    () -> client.chat("system", "user"));

            assertTrue(exception.getMessage().contains("HTTP 401"));
        } finally {
            server.stop(0);
        }
    }

    private AiProperties properties(HttpServer server, String path) {
        AiProperties properties = new AiProperties();
        properties.setEnabled(true);
        properties.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + path);
        properties.setApiKey("test-key");
        properties.setModel("demo-model");
        properties.setTimeoutSeconds(5);
        return properties;
    }
}
