package com.tick.assessment.internal;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.tick.assessment.api.AssessmentQuery;
import com.tick.assessment.internal.persistence.BaseTestRecord;
import com.tick.assessment.internal.persistence.TestRecord;
import com.tick.assessment.internal.persistence.TestRecordMapper;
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

class AssessmentQueryImplTest {
    private static final LocalDateTime TIME = LocalDateTime.of(2026, 12, 1, 9, 30);

    private final TestRecordMapper testRecordMapper = mock(TestRecordMapper.class);
    private final AssessmentQuery query = new AssessmentQueryImpl(testRecordMapper);

    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, BaseTestRecord.class);
        TableInfoHelper.initTableInfo(assistant, TestRecord.class);
    }

    @Test
    void emptyArgumentsSkipQueries() {
        assertTrue(query.wordAttempts(List.of(), List.of("cet4"), null).isEmpty());
        assertTrue(query.wordAttempts(List.of(7), List.of(), TIME).isEmpty());
        assertTrue(query.questionSetAttempts(List.of(7), List.of(), TIME).isEmpty());
        assertTrue(query.questionSetAttempts(Arrays.asList((Integer) null), List.of(1), TIME).isEmpty());
        verifyNoInteractions(testRecordMapper);
    }

    @Test
    void wordAttemptsMapSourceAndKeepZeroForNullScore() {
        TestRecord first = new TestRecord();
        first.setAccountId(7);
        first.setSource("cet4");
        first.setScore(90);
        first.setCreatedAt(TIME);
        TestRecord second = new TestRecord();
        second.setAccountId(8);
        second.setSource("cet6");
        second.setScore(null);
        second.setCreatedAt(TIME.plusMinutes(5));
        when(testRecordMapper.selectList(any())).thenReturn(List.of(first, second));

        List<AssessmentQuery.Attempt> attempts = query.wordAttempts(List.of(7, 8), List.of("cet4", "cet6"), TIME);

        assertEquals(List.of(
                new AssessmentQuery.Attempt(7, "cet4", null, 90, TIME),
                new AssessmentQuery.Attempt(8, "cet6", null, 0, TIME.plusMinutes(5))), attempts);
    }

    @Test
    void questionSetAttemptsMapQuestionSetId() {
        TestRecord record = new TestRecord();
        record.setAccountId(7);
        record.setSetId(1);
        record.setScore(70);
        record.setCreatedAt(TIME);
        when(testRecordMapper.selectList(any())).thenReturn(List.of(record));

        List<AssessmentQuery.Attempt> attempts = query.questionSetAttempts(List.of(7), List.of(1), TIME);

        assertEquals(List.of(new AssessmentQuery.Attempt(7, null, 1, 70, TIME)), attempts);
    }
}
