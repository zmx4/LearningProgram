package com.tick.assessment.web;

import com.tick.entity.RestBean;
import com.tick.assessment.internal.persistence.Dictionary;
import com.tick.assessment.internal.DictionaryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 词典查词接口，支持 query 参数与路径参数两种方式查词。
 */
@RestController
@RequestMapping("/api/dictionary")
public class DictionaryController {
    private final DictionaryService dictionaryService;

    public DictionaryController(DictionaryService dictionaryService) {
        this.dictionaryService = dictionaryService;
    }

    @GetMapping
    public RestBean<Dictionary> findByQuery(@RequestParam(required = false) String word) {
        return find(word);
    }

    @GetMapping("/{word}")
    public RestBean<Dictionary> findByPath(@PathVariable String word) {
        return find(word);
    }

    private RestBean<Dictionary> find(String word) {
        if (word == null || word.isBlank() || word.length() > 255) {
            return RestBean.failure(400, "单词参数不能为空且长度不能超过255个字符");
        }

        Dictionary dictionary = dictionaryService.findByWord(word.trim());
        if (dictionary == null) {
            return RestBean.failure(404, "单词不存在");
        }
        return RestBean.success(dictionary);
    }
}
