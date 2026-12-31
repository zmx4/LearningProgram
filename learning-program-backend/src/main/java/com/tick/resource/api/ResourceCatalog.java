package com.tick.resource.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 资源目录：按 ID 批量提供资源摘要，供小组发布任务等场景引用学习资源。
 */
public interface ResourceCatalog {
    /** 资源摘要，title 为资源标题。 */
    record Summary(Integer id, String title) {
    }

    /**
     * 批量查询资源摘要。忽略空 ID、重复 ID 与不存在的资源，返回以资源 ID 为键的映射。
     */
    Map<Integer, Summary> findByIds(Collection<Integer> ids);

    /**
     * 查询单个资源摘要，id 为空或资源不存在时返回 null。
     */
    default Summary findById(Integer id) {
        return id == null ? null : findByIds(List.of(id)).get(id);
    }
}
