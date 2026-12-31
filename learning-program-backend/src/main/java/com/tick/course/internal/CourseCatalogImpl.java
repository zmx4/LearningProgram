package com.tick.course.internal;

import com.tick.course.api.CourseCatalog;
import com.tick.course.internal.persistence.Course;
import com.tick.course.internal.persistence.CourseMapper;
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
 * 课程目录实现：按 ID 集合一次批量读取课程标题。
 */
@Service
public class CourseCatalogImpl implements CourseCatalog {
    private final CourseMapper courseMapper;

    public CourseCatalogImpl(CourseMapper courseMapper) {
        this.courseMapper = courseMapper;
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
        List<Course> courses = courseMapper.selectBatchIds(unique);
        if (courses.isEmpty()) {
            return Map.of();
        }
        Map<Integer, Summary> summaries = new HashMap<>();
        for (Course course : courses) {
            summaries.put(course.getId(), new Summary(course.getId(), course.getTitle()));
        }
        return Map.copyOf(summaries);
    }
}
