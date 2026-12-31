package com.tick.course.internal;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.tick.course.api.CourseCatalog;
import com.tick.course.internal.persistence.Course;
import com.tick.course.internal.persistence.CourseMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CourseCatalogImplTest {
    private final CourseMapper courseMapper = mock(CourseMapper.class);
    private final CourseCatalog catalog = new CourseCatalogImpl(courseMapper);

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), Course.class);
    }

    @Test
    void emptyOrNullIdsSkipQueries() {
        assertTrue(catalog.findByIds(null).isEmpty());
        assertTrue(catalog.findByIds(List.of()).isEmpty());
        assertTrue(catalog.findByIds(Arrays.asList((Integer) null)).isEmpty());
        assertNull(catalog.findById(null));
        verifyNoInteractions(courseMapper);
    }

    @Test
    void returnsTitlesAndIgnoresMissingCourses() {
        when(courseMapper.selectBatchIds(anyCollection())).thenReturn(List.of(
                new Course(1, "Java 入门", null, null, 1, 10, LocalDateTime.of(2026, 10, 1, 10, 0))));

        Map<Integer, CourseCatalog.Summary> result = catalog.findByIds(List.of(1, 1, 99));

        assertEquals(Map.of(1, new CourseCatalog.Summary(1, "Java 入门")), result);
        assertEquals(new CourseCatalog.Summary(1, "Java 入门"), catalog.findById(1));
        verify(courseMapper, org.mockito.Mockito.times(2)).selectBatchIds(anyCollection());
    }
}
