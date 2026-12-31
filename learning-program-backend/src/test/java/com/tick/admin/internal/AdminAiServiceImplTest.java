package com.tick.admin.internal;

import com.tick.admin.web.request.AiChapterSummaryRequestVO;
import com.tick.admin.web.request.AiNotificationDraftRequestVO;
import com.tick.admin.web.request.AiQuestionGenerateVO;
import com.tick.admin.web.response.AiChapterSummaryResponseVO;
import com.tick.admin.web.response.AiNotificationDraftResponseVO;
import com.tick.admin.web.response.AiQuestionDraftVO;
import com.tick.ai.AiClient;
import com.tick.assessment.internal.QuestionValidatorImpl;
import com.tick.exception.AiUnavailableException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminAiServiceImplTest {

    @Test
    void generateQuestionsParsesValidDraftsAndSkipsInvalidOrDuplicateItems() {
        AtomicReference<String> capturedPrompt = new AtomicReference<>();
        AiClient client = (systemPrompt, userPrompt) -> {
            capturedPrompt.set(systemPrompt + "\n---\n" + userPrompt);
            return "```json\n{\"questions\":["
                    + "{\"kind\":\"single\",\"content\":{\"stem\":\"HTTP 默认端口是？\",\"options\":[{\"key\":\"A\",\"text\":\"21\"},{\"key\":\"B\",\"text\":\"80\"}],\"answer\":[\"B\"],\"analysis\":\"HTTP 默认端口为 **80**。\"}},"
                    + "{\"kind\":\"single\",\"content\":{\"stem\":\"HTTP 默认端口是？\",\"options\":[{\"key\":\"A\",\"text\":\"21\"},{\"key\":\"B\",\"text\":\"80\"}],\"answer\":[\"B\"]}},"
                    + "{\"kind\":\"single\",\"content\":{\"stem\":\"答案不在选项中的题目\",\"options\":[{\"key\":\"A\",\"text\":\"21\"},{\"key\":\"B\",\"text\":\"80\"}],\"answer\":[\"C\"]}},"
                    + "{\"kind\":\"single\",\"content\":{\"stem\":\"HTTPS 默认端口是？\",\"options\":[{\"key\":\"A\",\"text\":\"443\"},{\"key\":\"B\",\"text\":\"8080\"}],\"answer\":[\"A\"]}}"
                    + "]}\n```";
        };
        AdminAiServiceImpl service = new AdminAiServiceImpl(client, new QuestionValidatorImpl());
        AiQuestionGenerateVO request = new AiQuestionGenerateVO();
        request.setKind("single");
        request.setMaterial("HTTP 协议基础");
        request.setCount(3);

        List<AiQuestionDraftVO> drafts = service.generateQuestions(request);

        assertEquals(2, drafts.size());
        assertEquals("single", drafts.get(0).kind());
        assertEquals("HTTP 默认端口是？", drafts.get(0).content().stem());
        assertEquals(List.of("B"), drafts.get(0).content().answer());
        assertTrue(drafts.get(0).content().analysis().contains("80"));
        assertEquals("HTTPS 默认端口是？", drafts.get(1).content().stem());
        assertTrue(capturedPrompt.get().contains("HTTP 协议基础"));
        assertTrue(capturedPrompt.get().contains("3 道"));
        assertTrue(capturedPrompt.get().contains("\"kind\":\"single\""));
    }

    @Test
    void generateQuestionsAcceptsBlankKind() {
        AiClient client = (systemPrompt, userPrompt) -> "{\"questions\":[{\"kind\":\"blank\",\"content\":"
                + "{\"stem\":\"____ 是 HTTP 的默认端口。\",\"options\":[],\"answer\":[\"80\"],\"analysis\":\"默认端口 80。\"}}]}";
        AdminAiServiceImpl service = new AdminAiServiceImpl(client, new QuestionValidatorImpl());
        AiQuestionGenerateVO request = new AiQuestionGenerateVO();
        request.setKind("blank");
        request.setMaterial("HTTP 默认端口");
        request.setCount(1);

        List<AiQuestionDraftVO> drafts = service.generateQuestions(request);

        assertEquals(1, drafts.size());
        assertEquals("blank", drafts.get(0).kind());
        assertEquals(List.of("80"), drafts.get(0).content().answer());
        assertTrue(drafts.get(0).content().options().isEmpty());
    }

    @Test
    void generateQuestionsRejectsWhenNoDraftPassesValidation() {
        AiClient client = (systemPrompt, userPrompt) -> "{\"questions\":[{\"kind\":\"single\",\"content\":"
                + "{\"stem\":\"缺选项\",\"options\":[],\"answer\":[\"A\"]}}]}";
        AdminAiServiceImpl service = new AdminAiServiceImpl(client, new QuestionValidatorImpl());
        AiQuestionGenerateVO request = new AiQuestionGenerateVO();
        request.setKind("single");
        request.setMaterial("测试材料");
        request.setCount(1);

        AiUnavailableException exception = assertThrows(AiUnavailableException.class,
                () -> service.generateQuestions(request));
        assertTrue(exception.getMessage().contains("均未通过校验"));
        assertTrue(exception.getMessage().contains("单选"));
    }

    @Test
    void generateQuestionsRejectsUnparseableResponseAndBadInput() {
        AdminAiServiceImpl badResponse = new AdminAiServiceImpl((system, user) -> "抱歉，我无法生成题目", new QuestionValidatorImpl());
        AiQuestionGenerateVO request = new AiQuestionGenerateVO();
        request.setKind("multiple");
        request.setMaterial("计算机网络");
        request.setCount(2);
        assertThrows(AiUnavailableException.class, () -> badResponse.generateQuestions(request));

        AdminAiServiceImpl service = new AdminAiServiceImpl((system, user) -> "{}", new QuestionValidatorImpl());
        AiQuestionGenerateVO blankMaterial = new AiQuestionGenerateVO();
        blankMaterial.setKind("single");
        blankMaterial.setMaterial(" ");
        assertThrows(IllegalArgumentException.class, () -> service.generateQuestions(blankMaterial));

        AiQuestionGenerateVO tooMany = new AiQuestionGenerateVO();
        tooMany.setKind("single");
        tooMany.setMaterial("计算机网络");
        tooMany.setCount(11);
        assertThrows(IllegalArgumentException.class, () -> service.generateQuestions(tooMany));

        AiQuestionGenerateVO badKind = new AiQuestionGenerateVO();
        badKind.setKind("essay");
        badKind.setMaterial("计算机网络");
        assertThrows(IllegalArgumentException.class, () -> service.generateQuestions(badKind));
    }

    @Test
    void summarizeChapterStripsCodeFence() {
        AiClient client = (systemPrompt, userPrompt) -> "```markdown\n### 本章摘要\n本章介绍 HTTP 协议。\n```";
        AdminAiServiceImpl service = new AdminAiServiceImpl(client, new QuestionValidatorImpl());
        AiChapterSummaryRequestVO request = new AiChapterSummaryRequestVO();
        request.setTitle("HTTP 基础");
        request.setContent("HTTP 是超文本传输协议，默认端口为 80，HTTPS 默认端口为 443。");

        AiChapterSummaryResponseVO response = service.summarizeChapter(request);

        assertEquals("### 本章摘要\n本章介绍 HTTP 协议。", response.summary());
    }

    @Test
    void summarizeChapterRejectsTooShortOrTooLongContent() {
        AdminAiServiceImpl service = new AdminAiServiceImpl((system, user) -> "### 本章摘要", new QuestionValidatorImpl());
        AiChapterSummaryRequestVO tooShort = new AiChapterSummaryRequestVO();
        tooShort.setTitle("标题");
        tooShort.setContent("太短");
        assertThrows(IllegalArgumentException.class, () -> service.summarizeChapter(tooShort));

        AiChapterSummaryRequestVO tooLong = new AiChapterSummaryRequestVO();
        tooLong.setTitle("标题");
        tooLong.setContent("a".repeat(AdminAiServiceImpl.MAX_CHAPTER_CONTENT_CHARS + 1));
        assertThrows(IllegalArgumentException.class, () -> service.summarizeChapter(tooLong));
    }

    @Test
    void draftNotificationParsesAndTruncatesOverlongFields() {
        String longTitle = "标".repeat(100);
        String longContent = "内".repeat(600);
        AiClient client = (systemPrompt, userPrompt) -> "{\"title\":\"" + longTitle + "\",\"content\":\"" + longContent + "\"}";
        AdminAiServiceImpl service = new AdminAiServiceImpl(client, new QuestionValidatorImpl());
        AiNotificationDraftRequestVO request = new AiNotificationDraftRequestVO();
        request.setPurpose("提醒用户周五晚系统维护");
        request.setAudience("全体用户");

        AiNotificationDraftResponseVO response = service.draftNotification(request);

        assertEquals(AdminAiServiceImpl.NOTIFICATION_TITLE_LIMIT, response.title().length());
        assertEquals(AdminAiServiceImpl.NOTIFICATION_CONTENT_LIMIT, response.content().length());
    }

    @Test
    void draftNotificationRejectsIncompleteOrMalformedResponse() {
        AiNotificationDraftRequestVO request = new AiNotificationDraftRequestVO();
        request.setPurpose("发布新功能");

        AdminAiServiceImpl incomplete = new AdminAiServiceImpl((system, user) -> "{\"title\":\"只有标题\"}", new QuestionValidatorImpl());
        assertThrows(AiUnavailableException.class, () -> incomplete.draftNotification(request));

        AdminAiServiceImpl malformed = new AdminAiServiceImpl((system, user) -> "not json", new QuestionValidatorImpl());
        assertThrows(AiUnavailableException.class, () -> malformed.draftNotification(request));

        AdminAiServiceImpl service = new AdminAiServiceImpl((system, user) -> "{}", new QuestionValidatorImpl());
        AiNotificationDraftRequestVO blankPurpose = new AiNotificationDraftRequestVO();
        blankPurpose.setPurpose(" ");
        assertThrows(IllegalArgumentException.class, () -> service.draftNotification(blankPurpose));
    }
}
