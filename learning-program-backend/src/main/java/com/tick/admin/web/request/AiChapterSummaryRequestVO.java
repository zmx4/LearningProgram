package com.tick.admin.web.request;

import lombok.Data;

/**
 * 管理端 AI 生成章节摘要请求。
 */
@Data
public class AiChapterSummaryRequestVO {

    private String title;

    private String content;
}
