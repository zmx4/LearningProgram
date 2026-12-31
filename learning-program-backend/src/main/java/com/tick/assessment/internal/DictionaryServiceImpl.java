package com.tick.assessment.internal;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.tick.assessment.internal.persistence.Dictionary;
import com.tick.assessment.internal.persistence.DictionaryMapper;
import com.tick.assessment.internal.DictionaryService;
import org.springframework.stereotype.Service;

/**
 * 词典查询服务实现。
 */
@Service
public class DictionaryServiceImpl extends ServiceImpl<DictionaryMapper, Dictionary>
        implements DictionaryService {

    @Override
    public Dictionary findByWord(String word) {
        return query()
                .eq("word", word)
                .last("LIMIT 1")
                .one();
    }
}
