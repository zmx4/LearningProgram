package com.tick.assessment.internal;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tick.assessment.api.AssessmentQuery;
import com.tick.assessment.internal.persistence.TestCategory;
import com.tick.assessment.internal.persistence.TestRecord;
import com.tick.assessment.internal.persistence.TestRecordMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 测试成绩事实查询实现：按来源一次批量读取原始记录，不在模块内做达标判定。
 */
@Service
public class AssessmentQueryImpl implements AssessmentQuery {
    private final TestRecordMapper testRecordMapper;

    public AssessmentQueryImpl(TestRecordMapper testRecordMapper) {
        this.testRecordMapper = testRecordMapper;
    }

    @Override
    public List<Attempt> wordAttempts(Collection<Integer> accountIds, Collection<String> sources,
                                      LocalDateTime since) {
        Set<Integer> accounts = cleanIds(accountIds);
        Set<String> cleanSources = sources == null ? Set.of()
                : sources.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (accounts.isEmpty() || cleanSources.isEmpty()) {
            return List.of();
        }
        List<TestRecord> records = testRecordMapper.selectList(new LambdaQueryWrapper<TestRecord>()
                .select(TestRecord::getAccountId, TestRecord::getSource, TestRecord::getScore, TestRecord::getCreatedAt)
                .eq(TestRecord::getCategory, TestCategory.WORD.getCode())
                .in(TestRecord::getAccountId, accounts)
                .in(TestRecord::getSource, cleanSources)
                .ge(since != null, TestRecord::getCreatedAt, since));
        return records.stream()
                .map(record -> new Attempt(record.getAccountId(), record.getSource(), null,
                        record.getScore() == null ? 0 : record.getScore(), record.getCreatedAt()))
                .toList();
    }

    @Override
    public List<Attempt> questionSetAttempts(Collection<Integer> accountIds, Collection<Integer> questionSetIds,
                                             LocalDateTime since) {
        Set<Integer> accounts = cleanIds(accountIds);
        Set<Integer> sets = cleanIds(questionSetIds);
        if (accounts.isEmpty() || sets.isEmpty()) {
            return List.of();
        }
        List<TestRecord> records = testRecordMapper.selectList(new LambdaQueryWrapper<TestRecord>()
                .select(TestRecord::getAccountId, TestRecord::getSetId, TestRecord::getScore, TestRecord::getCreatedAt)
                .eq(TestRecord::getCategory, TestCategory.KNOWLEDGE.getCode())
                .in(TestRecord::getAccountId, accounts)
                .in(TestRecord::getSetId, sets)
                .ge(since != null, TestRecord::getCreatedAt, since));
        return records.stream()
                .map(record -> new Attempt(record.getAccountId(), null, record.getSetId(),
                        record.getScore() == null ? 0 : record.getScore(), record.getCreatedAt()))
                .toList();
    }

    private static Set<Integer> cleanIds(Collection<Integer> ids) {
        return ids == null ? Set.of()
                : ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
    }
}
