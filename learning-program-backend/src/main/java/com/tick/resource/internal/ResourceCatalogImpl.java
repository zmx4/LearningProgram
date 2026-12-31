package com.tick.resource.internal;

import com.tick.resource.api.ResourceCatalog;
import com.tick.resource.internal.persistence.LearningResource;
import com.tick.resource.internal.persistence.LearningResourceMapper;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 资源目录实现：按 ID 集合一次批量读取资源标题。
 */
@Service
public class ResourceCatalogImpl implements ResourceCatalog {
    private final LearningResourceMapper resourceMapper;

    public ResourceCatalogImpl(LearningResourceMapper resourceMapper) {
        this.resourceMapper = resourceMapper;
    }

    @Override
    public Map<Integer, Summary> findByIds(Collection<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        Set<Integer> unique = ids.stream().filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (unique.isEmpty()) {
            return Map.of();
        }
        List<LearningResource> resources = resourceMapper.selectBatchIds(unique);
        if (resources.isEmpty()) {
            return Map.of();
        }
        Map<Integer, Summary> summaries = new HashMap<>();
        for (LearningResource resource : resources) {
            summaries.put(resource.getId(), new Summary(resource.getId(), resource.getTitle()));
        }
        return Map.copyOf(summaries);
    }
}
