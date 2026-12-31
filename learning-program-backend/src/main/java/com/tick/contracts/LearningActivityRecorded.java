package com.tick.contracts;

/**
 * 账号发生学习活动，在原写事务中发布，订阅方在提交后处理。
 */
public record LearningActivityRecorded(Integer accountId) {
}
