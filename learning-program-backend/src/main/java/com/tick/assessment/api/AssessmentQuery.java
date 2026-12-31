package com.tick.assessment.api;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 测试成绩事实查询：向小组任务结算提供原始成绩记录，由调用方按各自规则判断是否达标。
 */
public interface AssessmentQuery {
    /**
     * 一条测试成绩事实。单词测试填 source（cet4 / cet6）且 questionSetId 为空；
     * 题集模式的知识测试填 questionSetId 且 source 为空。
     */
    record Attempt(Integer accountId, String source, Integer questionSetId, int score, LocalDateTime createdAt) {
    }

    /**
     * 查询指定成员在一段时间内的单词测试成绩，since 为 null 时不限时间。
     * 任一集合为空时返回空列表，不查询数据库。
     */
    List<Attempt> wordAttempts(Collection<Integer> accountIds, Collection<String> sources, LocalDateTime since);

    /**
     * 查询指定成员在一段时间内按题集提交的知识测试成绩，since 为 null 时不限时间。
     * 任一集合为空时返回空列表，不查询数据库。
     */
    List<Attempt> questionSetAttempts(Collection<Integer> accountIds, Collection<Integer> questionSetIds,
                                      LocalDateTime since);
}
