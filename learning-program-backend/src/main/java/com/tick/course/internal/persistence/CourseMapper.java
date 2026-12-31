package com.tick.course.internal.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tick.course.internal.persistence.Course;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CourseMapper extends BaseMapper<Course> {
}
