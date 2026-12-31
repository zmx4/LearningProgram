package com.tick.assessment.internal;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tick.assessment.api.QuestionSetCatalog;
import com.tick.assessment.internal.persistence.QuestionSet;
import com.tick.assessment.internal.persistence.QuestionSetItem;
import com.tick.assessment.internal.persistence.QuestionSetItemMapper;
import com.tick.assessment.internal.persistence.QuestionSetMapper;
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
 * 题集目录实现：一次批量取题集，再一次聚合题目数量。
 */
@Service
public class QuestionSetCatalogImpl implements QuestionSetCatalog {
    private final QuestionSetMapper questionSetMapper;
    private final QuestionSetItemMapper itemMapper;

    public QuestionSetCatalogImpl(QuestionSetMapper questionSetMapper, QuestionSetItemMapper itemMapper) {
        this.questionSetMapper = questionSetMapper;
        this.itemMapper = itemMapper;
    }

    private static Set<Integer> uniqueIds(Collection<Integer> ids) {
        return ids == null ? Set.of() : ids.stream().filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    @Override
    public Map<Integer, String> titlesByIds(Collection<Integer> ids) {
        Set<Integer> unique = uniqueIds(ids);
        if (unique.isEmpty()) {
            return Map.of();
        }
        return questionSetMapper.selectList(new LambdaQueryWrapper<QuestionSet>()
                        .select(QuestionSet::getId, QuestionSet::getTitle)
                        .in(QuestionSet::getId, unique))
                .stream().collect(Collectors.toUnmodifiableMap(QuestionSet::getId, QuestionSet::getTitle));
    }

    @Override
    public Map<Integer, Summary> findByIds(Collection<Integer> ids) {
        Set<Integer> unique = uniqueIds(ids);
        if (unique.isEmpty()) {
            return Map.of();
        }
        List<QuestionSet> sets = questionSetMapper.selectBatchIds(unique);
        if (sets.isEmpty()) {
            return Map.of();
        }
        List<Integer> existingIds = sets.stream().map(QuestionSet::getId).toList();
        Map<Integer, Integer> counts = itemMapper.selectList(new LambdaQueryWrapper<QuestionSetItem>()
                        .select(QuestionSetItem::getSetId)
                        .in(QuestionSetItem::getSetId, existingIds))
                .stream()
                .collect(Collectors.groupingBy(QuestionSetItem::getSetId, Collectors.summingInt(item -> 1)));
        Map<Integer, Summary> summaries = new HashMap<>();
        for (QuestionSet set : sets) {
            summaries.put(set.getId(), new Summary(set.getId(), set.getTitle(), set.getDescription(),
                    counts.getOrDefault(set.getId(), 0)));
        }
        return Map.copyOf(summaries);
    }
}
