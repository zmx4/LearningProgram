package com.tick.admin.internal;

import com.tick.admin.web.request.AiChapterSummaryRequestVO;
import com.tick.admin.web.request.AiNotificationDraftRequestVO;
import com.tick.admin.web.request.AiQuestionGenerateVO;
import com.tick.admin.web.response.AiChapterSummaryResponseVO;
import com.tick.admin.web.response.AiNotificationDraftResponseVO;
import com.tick.admin.web.response.AiQuestionDraftVO;

import java.util.List;

/**
 * 管理端 AI 辅助能力：只生成草稿并返回给管理员确认，不会直接写入业务数据。
 */
public interface AdminAiService {

    /**
     * 按题型与参考材料生成题目草稿，已通过项目既有题型校验。
     */
    List<AiQuestionDraftVO> generateQuestions(AiQuestionGenerateVO vo);

    /**
     * 根据章节标题与正文生成 Markdown 摘要。
     */
    AiChapterSummaryResponseVO summarizeChapter(AiChapterSummaryRequestVO vo);

    /**
     * 根据通知目的生成站内通知标题与正文草稿。
     */
    AiNotificationDraftResponseVO draftNotification(AiNotificationDraftRequestVO vo);
}
