package com.tick.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 从 HTTP 边界验证通知，迁移服务和 Mapper 时不需要修改测试。 */
@SpringBootTest(properties = "learning.mail.queue.enabled=false")
@Transactional
class NotificationContractTest {
    private static final String BASE = "/api/notifications";
    private static final String SUCCESS = """
            {"code":200,"data":null,"message":"success"}
            """;
    private MockMvc mvc;

    @TestConfiguration(proxyBeanMethods = false)
    static class TestDatabase {
        @Bean
        EmbeddedDatabase dataSource() {
            return new EmbeddedDatabaseBuilder().generateUniqueName(true)
                    .setType(EmbeddedDatabaseType.H2).setScriptEncoding("UTF-8")
                    .addScript("classpath:notifications/schema.sql").build();
        }
    }

    @BeforeEach
    void setUp(@Autowired WebApplicationContext context) {
        // 使用实际的 Spring Security 规则，省去依赖外部 Redis 的流量过滤器。
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private MockHttpServletRequestBuilder asAccount(int id, MockHttpServletRequestBuilder request) {
        // 与 JwtAuthorizeFilter 写入的请求属性保持一致。
        return request.with(user("student" + id).roles("user")).requestAttr("id", id);
    }

    @Test
    void requiresAuthenticationOnAllFourRoutes() throws Exception {
        for (var request : List.of(get(BASE), get(BASE + "/unread-count"),
                post(BASE + "/13/read"), post(BASE + "/read-all"))) {
            mvc.perform(request).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(401));
        }
    }

    @Test
    void listsOwnNotificationsNewestFirstWithClientFieldNames() throws Exception {
        String expected = new ClassPathResource("notifications/list.json").getContentAsString(StandardCharsets.UTF_8);
        mvc.perform(asAccount(7, get(BASE)))
                .andExpect(status().isOk())
                .andExpect(content().json(expected, JsonCompareMode.STRICT));
    }

    @Test
    void emptyInboxKeepsListAndCount() throws Exception {
        mvc.perform(asAccount(9, get(BASE)))
                .andExpect(status().isOk()).andExpect(content().json("""
                        {"code":200,"data":{"items":[],"unreadCount":0},"message":"success"}
                        """, JsonCompareMode.STRICT));
        assertUnread(9, 0);
    }

    @Test
    void marksOneReadAndUpdatesBadge() throws Exception {
        assertUnread(7, 2);
        mvc.perform(asAccount(7, post(BASE + "/13/read")))
                .andExpect(status().isOk()).andExpect(content().json(SUCCESS, JsonCompareMode.STRICT));
        assertUnread(7, 1);
        mvc.perform(asAccount(7, get(BASE)))
                .andExpect(jsonPath("$.data.items[0].read").value(true))
                .andExpect(jsonPath("$.data.items[2].read").value(false));
        assertUnread(8, 1);
    }

    @Test
    void missingAndOtherAccountsNotificationsHaveSameBusinessError() throws Exception {
        for (int id : List.of(14, 999)) {
            mvc.perform(asAccount(7, post(BASE + "/{id}/read", id)))
                    .andExpect(status().isOk()).andExpect(content().json("""
                            {"code":404,"data":null,"message":"通知不存在"}
                            """, JsonCompareMode.STRICT));
        }
        assertUnread(8, 1);
    }

    @Test
    void markAllIsScopedAndRepeatable() throws Exception {
        for (int i = 0; i < 2; i++) {
            mvc.perform(asAccount(7, post(BASE + "/read-all")))
                    .andExpect(status().isOk()).andExpect(content().json(SUCCESS, JsonCompareMode.STRICT));
            assertUnread(7, 0);
        }
        assertUnread(8, 1);
    }

    private void assertUnread(int accountId, int count) throws Exception {
        mvc.perform(asAccount(accountId, get(BASE + "/unread-count")))
                .andExpect(status().isOk()).andExpect(content().json("""
                        {"code":200,"data":{"count":%d},"message":"success"}
                        """.formatted(count), JsonCompareMode.STRICT));
    }
}
