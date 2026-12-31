package com.tick.course.internal;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tick.course.api.CourseProgressQuery;
import com.tick.course.internal.persistence.CourseChapter;
import com.tick.course.internal.persistence.CourseChapterMapper;
import com.tick.course.internal.persistence.CourseProgress;
import com.tick.course.internal.persistence.CourseProgressMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 课程学习进度事实查询实现：一次读取章节总数，再一次按成员聚合进度，不在模块内做完成判定。
 */
@Service
public class CourseProgressQueryImpl implements CourseProgressQuery {
    private final CourseChapterMapper chapterMapper;
    private final CourseProgressMapper progressMapper;

    public CourseProgressQueryImpl(CourseChapterMapper chapterMapper, CourseProgressMapper progressMapper) {
        this.chapterMapper = chapterMapper;
        this.progressMapper = progressMapper;
    }

    @Override
    public List<Coverage> coverage(Collection<Integer> accountIds, Collection<Integer> courseIds) {
        Set<Integer> accounts = cleanIds(accountIds);
        Set<Integer> courses = cleanIds(courseIds);
        if (accounts.isEmpty() || courses.isEmpty()) {
            return List.of();
        }
        Map<Integer, Integer> totals = chapterMapper.selectList(new LambdaQueryWrapper<CourseChapter>()
                        .select(CourseChapter::getCourseId)
                        .in(CourseChapter::getCourseId, courses))
                .stream()
                .collect(Collectors.groupingBy(CourseChapter::getCourseId, Collectors.summingInt(chapter -> 1)));
        List<CourseProgress> rows = progressMapper.selectList(new LambdaQueryWrapper<CourseProgress>()
                .select(CourseProgress::getAccountId, CourseProgress::getCourseId, CourseProgress::getUpdatedAt)
                .in(CourseProgress::getCourseId, courses)
                .in(CourseProgress::getAccountId, accounts));
        Map<String, List<CourseProgress>> grouped = rows.stream()
                .collect(Collectors.groupingBy(row -> row.getAccountId() + "_" + row.getCourseId(),
                        LinkedHashMap::new, Collectors.toList()));
        List<Coverage> result = new ArrayList<>(grouped.size());
        for (List<CourseProgress> group : grouped.values()) {
            CourseProgress first = group.get(0);
            LocalDateTime lastStudiedAt = group.stream().map(CourseProgress::getUpdatedAt)
                    .filter(Objects::nonNull).max(LocalDateTime::compareTo).orElse(null);
            result.add(new Coverage(first.getAccountId(), first.getCourseId(),
                    totals.getOrDefault(first.getCourseId(), 0), group.size(), lastStudiedAt));
        }
        return List.copyOf(result);
    }

    private static Set<Integer> cleanIds(Collection<Integer> ids) {
        return ids == null ? Set.of()
                : ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
    }
}
