package com.tick.exception;

/**
 * AI 功能未启用或模型服务调用失败。由统一异常处理转换为 503 业务码，提示管理员检查配置或稍后重试。
 */
public class AiUnavailableException extends RuntimeException {

    public AiUnavailableException(String message) {
        super(message);
    }
}
