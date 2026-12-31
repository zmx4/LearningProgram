package com.tick.admin.web;

import com.tick.ai.AiClient;
import com.tick.exception.AiUnavailableException;
import com.tick.ratelimit.RedisRateLimiter;
import com.tick.support.ContractDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"learning.mail.queue.enabled=false", "oss.enable=false"})
@Import(ContractDatabase.class)
class AdminAiContractTest {
    private static final String QUESTIONS = "/questions/generate";
    private static final String SUMMARY = "/courses/chapter-summary";
    private static final String DRAFT = "/notifications/draft";
    private static final String NOTICE = """
            {"purpose":"课程更新","audience":"全体用户"}
            """;

    @MockitoBean AiClient client;
    @MockitoBean RedisRateLimiter limiter;
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private MockHttpServletRequestBuilder admin(String path, String body) {
        return post("/api/admin/ai" + path).with(user("teacher").roles("admin"))
                .requestAttr("id", 9).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    void anonymousAndOrdinaryUsersCannotGenerateDrafts() throws Exception {
        for (String path : new String[]{QUESTIONS, SUMMARY, DRAFT}) {
            mvc.perform(post("/api/admin/ai" + path)).andExpect(status().isUnauthorized());
            mvc.perform(post("/api/admin/ai" + path).with(user("student").roles("user")))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(client, limiter);
    }

    @Test
    void questionsUseAssessmentValidationAndKeepTheDraftShape() throws Exception {
        when(limiter.allow(anyString(), eq(10), eq(60))).thenReturn(true);
        when(client.chat(anyString(), anyString())).thenReturn("""
                {"questions":[{"kind":"blank","content":{"stem":"HTTP 默认端口是 ____。","answer":["80"]}}]}
                """);
        mvc.perform(admin(QUESTIONS, """
                {"kind":"blank","material":"网络协议","count":1}
                """)).andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data[0].kind").value("blank"))
                .andExpect(jsonPath("$.data[0].content.answer[0]").value("80"));
    }

    @Test
    void chapterAndNotificationDraftsKeepTheirResponseFields() throws Exception {
        when(limiter.allow(anyString(), eq(20), eq(60))).thenReturn(true);
        when(client.chat(anyString(), anyString())).thenReturn("学习摘要", """
                {"title":"课程更新","content":"第二章已上线。"}
                """);
        mvc.perform(admin(SUMMARY, """
                {"title":"第一章","content":"本章介绍网络协议及其主要特征。"}
                """)).andExpect(jsonPath("$.data.summary").value("学习摘要"));
        mvc.perform(admin(DRAFT, NOTICE)).andExpect(jsonPath("$.data.title").value("课程更新"))
                .andExpect(jsonPath("$.data.content").value("第二章已上线。"));
    }

    @Test
    void failuresKeepBusinessCodesAndShortCircuitBeforeModelAccess() throws Exception {
        when(limiter.allow(anyString(), eq(20), eq(60))).thenReturn(false, true, true);
        mvc.perform(admin(DRAFT, NOTICE)).andExpect(jsonPath("$.code").value(429));
        mvc.perform(admin(DRAFT, "{}")).andExpect(jsonPath("$.code").value(400));
        verifyNoInteractions(client);
        when(client.chat(anyString(), anyString())).thenThrow(new AiUnavailableException("服务不可用"));
        mvc.perform(admin(DRAFT, NOTICE)).andExpect(jsonPath("$.code").value(503));
    }
}
