package com.tick.course.internal;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.tick.course.api.CourseProgressQuery;
import com.tick.course.internal.persistence.CourseChapter;
import com.tick.course.internal.persistence.CourseChapterMapper;
import com.tick.course.internal.persistence.CourseProgress;
import com.tick.course.internal.persistence.CourseProgressMapper;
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

class CourseProgressQueryImplTest {
    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 1, 9, 0);
    private static final LocalDateTime T2 = LocalDateTime.of(2026, 12, 2, 9, 0);

    private final CourseChapterMapper chapterMapper = mock(CourseChapterMapper.class);
    private final CourseProgressMapper progressMapper = mock(CourseProgressMapper.class);
    private final CourseProgressQuery query = new CourseProgressQueryImpl(chapterMapper, progressMapper);

    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, CourseChapter.class);
        TableInfoHelper.initTableInfo(assistant, CourseProgress.class);
    }

    @Test
    void emptyArgumentsSkipQueries() {
        assertTrue(query.coverage(List.of(), List.of(1)).isEmpty());
        assertTrue(query.coverage(List.of(7), List.of()).isEmpty());
        assertTrue(query.coverage(Arrays.asList((Integer) null), List.of(1)).isEmpty());
        verifyNoInteractions(chapterMapper, progressMapper);
    }

    @Test
    void coverageAggregatesStudiedChaptersAndLastTimeByMemberAndCourse() {
        when(chapterMapper.selectList(any())).thenReturn(List.of(
                chapter(1), chapter(1), chapter(1), chapter(2)));
        when(progressMapper.selectList(any())).thenReturn(List.of(
                progress(7, 1, T1), progress(7, 1, T2), progress(8, 1, null)));

        List<CourseProgressQuery.Coverage> result = query.coverage(List.of(7, 8), List.of(1, 2));

        assertEquals(List.of(
                new CourseProgressQuery.Coverage(7, 1, 3, 2, T2),
                new CourseProgressQuery.Coverage(8, 1, 3, 1, null)), result);
    }

    private static CourseChapter chapter(int courseId) {
        CourseChapter chapter = new CourseChapter();
        chapter.setId(courseId * 10);
        chapter.setCourseId(courseId);
        return chapter;
    }

    private static CourseProgress progress(int accountId, int courseId, LocalDateTime updatedAt) {
        CourseProgress progress = new CourseProgress();
        progress.setAccountId(accountId);
        progress.setCourseId(courseId);
        progress.setUpdatedAt(updatedAt);
        return progress;
    }
}
