package com.tick.admin.web.response;

import com.tick.assessment.api.QuestionValidator;

/**
 * AI 生成的题目草稿。仅返回给管理端预览，不会自动入库。
 */
public record AiQuestionDraftVO(String kind, QuestionValidator.Content content) {
}
