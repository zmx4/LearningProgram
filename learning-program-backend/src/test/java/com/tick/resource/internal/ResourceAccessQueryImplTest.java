package com.tick.resource.internal;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.tick.resource.api.ResourceAccessQuery;
import com.tick.resource.internal.persistence.ResourceAccessLog;
import com.tick.resource.internal.persistence.ResourceAccessLogMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ResourceAccessQueryImplTest {
    private static final LocalDateTime SINCE = LocalDateTime.of(2026, 12, 1, 9, 0);

    private final ResourceAccessLogMapper logMapper = mock(ResourceAccessLogMapper.class);
    private final ResourceAccessQuery query = new ResourceAccessQueryImpl(logMapper);

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                ResourceAccessLog.class);
    }

    @Test
    void emptyArgumentsSkipQueries() {
        assertTrue(query.latest(List.of(), List.of(1), SINCE).isEmpty());
        assertTrue(query.latest(List.of(7), List.of(), SINCE).isEmpty());
        assertTrue(query.latest(Arrays.asList((Integer) null), List.of(1), SINCE).isEmpty());
        verifyNoInteractions(logMapper);
    }

    @Test
    void latestKeepsTheNewestAccessPerMemberAndResource() {
        when(logMapper.selectList(any())).thenReturn(List.of(
                access(7, 1, SINCE.plusMinutes(5)),
                access(7, 1, SINCE.plusMinutes(30)),
                access(8, 1, SINCE)));

        List<ResourceAccessQuery.Access> result = query.latest(List.of(7, 8), List.of(1), SINCE);

        assertEquals(List.of(
                new ResourceAccessQuery.Access(7, 1, SINCE.plusMinutes(30)),
                new ResourceAccessQuery.Access(8, 1, SINCE)), result);
    }

    private static ResourceAccessLog access(int accountId, int resourceId, LocalDateTime accessedAt) {
        ResourceAccessLog log = new ResourceAccessLog();
        log.setAccountId(accountId);
        log.setResourceId(resourceId);
        log.setAccessedAt(accessedAt);
        return log;
    }
}
