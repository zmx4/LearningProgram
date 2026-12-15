package com.tick.ai;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * AI 模型接入配置。默认关闭，只有 learning.ai.enabled=true 时才允许调用模型服务。
 * API Key 等敏感信息通过环境变量注入，不写死在仓库里。
 */
@Data
@Component
@ConfigurationProperties(prefix = "learning.ai")
public class AiProperties {

    private boolean enabled = false;

    /** OpenAI 兼容接口的基础地址，例如 https://api.openai.com/v1、Ollama 的 http://127.0.0.1:11434/v1 */
    private String baseUrl = "https://api.openai.com/v1";

    private String apiKey = "";

    private String model = "gpt-4o-mini";

    /** 单次请求超时时间（秒） */
    private int timeoutSeconds = 60;

    private int maxTokens = 4096;

    private double temperature = 0.3;
}
