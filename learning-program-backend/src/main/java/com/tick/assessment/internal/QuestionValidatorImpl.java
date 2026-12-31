package com.tick.assessment.internal;

import com.alibaba.fastjson2.JSON;
import com.tick.assessment.api.QuestionValidator;
import com.tick.assessment.internal.persistence.TestQuestionContent;
import com.tick.assessment.internal.persistence.TestQuestionKind;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 题型与题目内容校验实现：复用题库内部的题型枚举与内容规范化规则。
 */
@Service
public class QuestionValidatorImpl implements QuestionValidator {
    @Override
    public Kind resolveKind(String code) {
        TestQuestionKind kind = TestQuestionKind.fromCode(code);
        return new Kind(kind.getCode(), kind.getLabel());
    }

    @Override
    public Content parseAndValidate(Kind kind, String contentJson) {
        TestQuestionKind internalKind = TestQuestionKind.fromCode(kind == null ? null : kind.code());
        TestQuestionContent content = contentJson == null || contentJson.isBlank()
                ? new TestQuestionContent() : JSON.parseObject(contentJson, TestQuestionContent.class);
        if (content == null) {
            content = new TestQuestionContent();
        }
        content.normalizeAndValidate(internalKind);
        List<Option> options = new ArrayList<>();
        if (content.getOptions() != null) {
            for (var option : content.getOptions()) {
                options.add(new Option(option.getKey(), option.getText()));
            }
        }
        List<String> answer = content.getAnswer() == null ? List.of() : content.getAnswer();
        return new Content(content.getStem(), List.copyOf(options), List.copyOf(answer), content.getAnalysis());
    }
}
