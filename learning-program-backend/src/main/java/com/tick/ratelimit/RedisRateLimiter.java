package com.tick.ratelimit;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RedisRateLimiter {

    // INCR 和首次设置过期时间在同一 Lua 脚本执行，避免并发请求创建无过期时间的计数键。
    private static final DefaultRedisScript<Long> SCRIPT = new DefaultRedisScript<>("""
            local current = redis.call('INCR', KEYS[1])
            if current == 1 then
                redis.call('EXPIRE', KEYS[1], ARGV[1])
            end
            return current
            """, Long.class);

    private final StringRedisTemplate redis;

    public RedisRateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * 检查请求是否仍在限额内。窗口从该 key 首次递增时开始计时，达到限额的请求也会计入窗口。
     *
     * @param key 限流维度对应的 Redis 键
     * @param limit 窗口内允许的最大请求数
     * @param windowSeconds 固定窗口时长（秒）
     * @return 当前计数不超过限额时返回 {@code true}
     */
    public boolean allow(String key, int limit, int windowSeconds) {
        Long current = redis.execute(SCRIPT, List.of(key), String.valueOf(windowSeconds));
        return current != null && current <= limit;
    }
}
