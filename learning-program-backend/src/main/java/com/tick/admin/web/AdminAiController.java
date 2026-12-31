package com.tick.admin.web;

import com.tick.admin.internal.AdminAiService;
import com.tick.admin.web.request.AiChapterSummaryRequestVO;
import com.tick.admin.web.request.AiNotificationDraftRequestVO;
import com.tick.admin.web.request.AiQuestionGenerateVO;
import com.tick.admin.web.response.AiChapterSummaryResponseVO;
import com.tick.admin.web.response.AiNotificationDraftResponseVO;
import com.tick.admin.web.response.AiQuestionDraftVO;
import com.tick.audit.Audited;
import com.tick.ratelimit.RateLimit;
import com.tick.web.RestBean;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端 AI 辅助接口：出题草稿、章节摘要、通知文案。
 * 挂在 /api/admin 下，由 SecurityConfiguration 限定为 admin 角色；只返回草稿，不直接写库。
 */
@RestController
@RequestMapping("/api/admin/ai")
public class AdminAiController {

    private final AdminAiService adminAiService;

    public AdminAiController(AdminAiService adminAiService) {
        this.adminAiService = adminAiService;
    }

    @RateLimit(limit = 10, windowSeconds = 60, keyExpression = "#adminId")
    @Audited(action = "ADMIN_AI_GENERATE_QUESTIONS", resourceType = "ai", operatorIdExpression = "#adminId")
    @PostMapping("/questions/generate")
    public RestBean<List<AiQuestionDraftVO>> generateQuestions(
            @RequestBody(required = false) AiQuestionGenerateVO vo,
            @RequestAttribute("id") Integer adminId) {
        return RestBean.success(adminAiService.generateQuestions(vo));
    }

    @RateLimit(limit = 20, windowSeconds = 60, keyExpression = "#adminId")
    @Audited(action = "ADMIN_AI_CHAPTER_SUMMARY", resourceType = "ai", operatorIdExpression = "#adminId")
    @PostMapping("/courses/chapter-summary")
    public RestBean<AiChapterSummaryResponseVO> summarizeChapter(
            @RequestBody(required = false) AiChapterSummaryRequestVO vo,
            @RequestAttribute("id") Integer adminId) {
        return RestBean.success(adminAiService.summarizeChapter(vo));
    }

    @RateLimit(limit = 20, windowSeconds = 60, keyExpression = "#adminId")
    @Audited(action = "ADMIN_AI_NOTIFICATION_DRAFT", resourceType = "ai", operatorIdExpression = "#adminId")
    @PostMapping("/notifications/draft")
    public RestBean<AiNotificationDraftResponseVO> draftNotification(
            @RequestBody(required = false) AiNotificationDraftRequestVO vo,
            @RequestAttribute("id") Integer adminId) {
        return RestBean.success(adminAiService.draftNotification(vo));
    }
}
