package com.tick.ai;

/**
 * 模型调用抽象。管理端 AI 能力只依赖此接口，便于测试替换以及后续切换模型供应商。
 */
public interface AiClient {

    /**
     * 发送一次对话补全请求，返回模型输出的文本内容。
     *
     * @throws com.tick.exception.AiUnavailableException 未启用、超时或上游返回错误时抛出
     */
    String chat(String systemPrompt, String userPrompt);
}
