package com.tick.assessment.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 题集目录：按 ID 批量提供题集摘要与题量，供课程展示、小组发布任务等场景引用题集。
 */
public interface QuestionSetCatalog {
    /** 题集摘要，questionCount 为题集中题目数量。 */
    record Summary(Integer id, String title, String description, int questionCount) {
    }

    /**
     * 批量查询题集摘要。忽略空 ID、重复 ID 与不存在的题集，返回以题集 ID 为键的映射。
     */
    Map<Integer, Summary> findByIds(Collection<Integer> ids);

    /**
     * 查询单个题集摘要，id 为空或题集不存在时返回 null。
     */
    default Summary findById(Integer id) {
        return id == null ? null : findByIds(List.of(id)).get(id);
    }
}
