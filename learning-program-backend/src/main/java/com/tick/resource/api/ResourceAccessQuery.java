package com.tick.resource.api;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 资源访问事实查询：向小组任务结算提供成员对资源的最近访问时间，由调用方判断访问是否在任务发布之后。
 */
public interface ResourceAccessQuery {
    /** 某成员对某资源的一次访问事实，accessedAt 为该成员对该资源的最后访问时间。 */
    record Access(Integer accountId, Integer resourceId, LocalDateTime accessedAt) {
    }

    /**
     * 查询指定成员对指定资源的最后访问时间，since 不为空时忽略早于该时间的访问。
     * 返回仅包含存在有效访问记录的 (成员, 资源) 组合。任一集合为空时返回空列表，不查询数据库。
     */
    List<Access> latest(Collection<Integer> accountIds, Collection<Integer> resourceIds, LocalDateTime since);
}
