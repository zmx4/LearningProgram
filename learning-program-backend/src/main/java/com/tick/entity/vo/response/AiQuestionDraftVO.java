package com.tick.entity.vo.response;

import com.tick.entity.dto.TestQuestionContent;

/**
 * AI 生成的题目草稿。仅返回给管理端预览，不会自动入库。
 */
public record AiQuestionDraftVO(String kind, TestQuestionContent content) {
}
