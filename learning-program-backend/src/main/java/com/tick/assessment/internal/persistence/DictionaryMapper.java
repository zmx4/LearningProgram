package com.tick.assessment.internal.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tick.assessment.internal.persistence.Dictionary;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DictionaryMapper extends BaseMapper<Dictionary> {
}
