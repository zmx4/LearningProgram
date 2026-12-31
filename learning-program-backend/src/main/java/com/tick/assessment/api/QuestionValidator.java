package com.tick.assessment.api;

import java.util.List;

/**
 * 题型与题目内容校验入口：供管理端 AI 出题等外部模块复用 assessment 的题型规则。
 */
public interface QuestionValidator {
    /** 题型编码与中文名称，例如 single / 单选。 */
    record Kind(String code, String label) {
    }

    /** 选择题选项。 */
    record Option(String key, String text) {
    }

    /** 规范化后的题目内容，JSON 字段与题库存储结构一致。 */
    record Content(String stem, List<Option> options, List<String> answer, String analysis) {
    }

    /**
     * 解析题型编码（single / multiple / blank），不区分大小写并忽略首尾空白。
     *
     * @throws IllegalArgumentException 题型非法时抛出
     */
    Kind resolveKind(String code);

    /**
     * 解析并校验题目内容 JSON，返回规范化后的不可变内容。
     *
     * @param kind        期望题型，通常来自 {@link #resolveKind(String)}
     * @param contentJson 题目内容 JSON，结构与 {@link Content} 一致
     * @throws IllegalArgumentException 内容不合法时抛出，message 可直接展示
     */
    Content parseAndValidate(Kind kind, String contentJson);
}
