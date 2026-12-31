package com.tick.assessment.internal;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.tick.assessment.api.QuestionSetCatalog;
import com.tick.assessment.internal.persistence.QuestionSet;
import com.tick.assessment.internal.persistence.QuestionSetItem;
import com.tick.assessment.internal.persistence.QuestionSetItemMapper;
import com.tick.assessment.internal.persistence.QuestionSetMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class QuestionSetCatalogImplTest {
    private final QuestionSetMapper questionSetMapper = mock(QuestionSetMapper.class);
    private final QuestionSetItemMapper itemMapper = mock(QuestionSetItemMapper.class);
    private final QuestionSetCatalog catalog = new QuestionSetCatalogImpl(questionSetMapper, itemMapper);

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), QuestionSet.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), QuestionSetItem.class);
    }

    @Test
    void emptyOrNullIdsSkipQueries() {
        assertTrue(catalog.findByIds(null).isEmpty());
        assertTrue(catalog.findByIds(List.of()).isEmpty());
        assertTrue(catalog.findByIds(java.util.Arrays.asList((Integer) null)).isEmpty());
        assertTrue(catalog.findById(null) == null);
        assertTrue(catalog.titlesByIds(null).isEmpty());
        assertTrue(catalog.titlesByIds(List.of()).isEmpty());
        assertTrue(catalog.titlesByIds(java.util.Arrays.asList((Integer) null)).isEmpty());
        verifyNoInteractions(questionSetMapper, itemMapper);
    }

    @Test
    void bindingTitlesSkipQuestionItems() {
        when(questionSetMapper.selectList(any())).thenReturn(List.of(
                new QuestionSet(1, "第一章练习", null, null), new QuestionSet(2, "复习", null, null)));

        assertEquals(Map.of(1, "第一章练习", 2, "复习"), catalog.titlesByIds(List.of(1, 2, 1, 99)));
        verify(questionSetMapper).selectList(any());
        verifyNoInteractions(itemMapper);
    }

    @Test
    void returnsSummariesWithCountsAndIgnoresMissingSets() {
        when(questionSetMapper.selectBatchIds(anyCollection())).thenReturn(List.of(
                new QuestionSet(1, "第一章练习", "Java 入门题", LocalDateTime.of(2026, 10, 1, 10, 0))));
        when(itemMapper.selectList(any())).thenReturn(List.of(item(1), item(1), item(2)));

        Map<Integer, QuestionSetCatalog.Summary> result = catalog.findByIds(List.of(1, 1, 99));

        assertEquals(1, result.size());
        QuestionSetCatalog.Summary summary = result.get(1);
        assertEquals("第一章练习", summary.title());
        assertEquals("Java 入门题", summary.description());
        assertEquals(2, summary.questionCount());
    }

    @Test
    void missingSetsDoNotQueryItems() {
        when(questionSetMapper.selectBatchIds(anyCollection())).thenReturn(List.of());

        assertTrue(catalog.findByIds(List.of(99)).isEmpty());
        verify(itemMapper, never()).selectList(any());
    }

    private QuestionSetItem item(int setId) {
        return new QuestionSetItem(null, setId, 1);
    }
}
