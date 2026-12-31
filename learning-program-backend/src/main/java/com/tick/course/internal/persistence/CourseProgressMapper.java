package com.tick.course.internal.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tick.course.internal.persistence.CourseProgress;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CourseProgressMapper extends BaseMapper<CourseProgress> {
}
