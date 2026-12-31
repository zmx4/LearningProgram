package com.tick.course.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 课程目录：按 ID 批量提供课程摘要，供小组发布任务等场景引用课程。
 */
public interface CourseCatalog {
    /** 课程摘要，title 为课程标题。 */
    record Summary(Integer id, String title) {
    }

    /**
     * 批量查询课程摘要。忽略空 ID、重复 ID 与不存在的课程，返回以课程 ID 为键的映射。
     */
    Map<Integer, Summary> findByIds(Collection<Integer> ids);

    /**
     * 查询单个课程摘要，id 为空或课程不存在时返回 null。
     */
    default Summary findById(Integer id) {
        return id == null ? null : findByIds(List.of(id)).get(id);
    }
}
