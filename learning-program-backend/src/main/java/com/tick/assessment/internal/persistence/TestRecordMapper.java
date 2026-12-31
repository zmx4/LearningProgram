package com.tick.assessment.internal.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tick.assessment.internal.persistence.TestRecord;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TestRecordMapper extends BaseMapper<TestRecord> {
}
