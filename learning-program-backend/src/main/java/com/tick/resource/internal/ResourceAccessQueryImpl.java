package com.tick.resource.internal;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tick.resource.api.ResourceAccessQuery;
import com.tick.resource.internal.persistence.ResourceAccessLog;
import com.tick.resource.internal.persistence.ResourceAccessLogMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 资源访问事实查询实现：按成员与资源集合一次读取，返回每人每资源的最后访问时间。
 */
@Service
public class ResourceAccessQueryImpl implements ResourceAccessQuery {
    private final ResourceAccessLogMapper accessLogMapper;

    public ResourceAccessQueryImpl(ResourceAccessLogMapper accessLogMapper) {
        this.accessLogMapper = accessLogMapper;
    }

    @Override
    public List<Access> latest(Collection<Integer> accountIds, Collection<Integer> resourceIds,
                               LocalDateTime since) {
        Set<Integer> accounts = cleanIds(accountIds);
        Set<Integer> resources = cleanIds(resourceIds);
        if (accounts.isEmpty() || resources.isEmpty()) {
            return List.of();
        }
        List<ResourceAccessLog> rows = accessLogMapper.selectList(new LambdaQueryWrapper<ResourceAccessLog>()
                .select(ResourceAccessLog::getAccountId, ResourceAccessLog::getResourceId,
                        ResourceAccessLog::getAccessedAt)
                .in(ResourceAccessLog::getResourceId, resources)
                .in(ResourceAccessLog::getAccountId, accounts)
                .ge(since != null, ResourceAccessLog::getAccessedAt, since));
        Map<String, Access> latest = new LinkedHashMap<>();
        for (ResourceAccessLog row : rows) {
            String key = row.getAccountId() + "_" + row.getResourceId();
            LocalDateTime accessedAt = row.getAccessedAt();
            Access existing = latest.get(key);
            if (existing == null || accessedAt.isAfter(existing.accessedAt())) {
                latest.put(key, new Access(row.getAccountId(), row.getResourceId(), accessedAt));
            }
        }
        return List.copyOf(latest.values());
    }

    private static Set<Integer> cleanIds(Collection<Integer> ids) {
        return ids == null ? Set.of()
                : ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
    }
}
