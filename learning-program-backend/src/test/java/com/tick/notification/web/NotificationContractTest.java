package com.tick.notification.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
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
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
                    .addScript("classpath:notifications/schema.sql")
                    .addScript("classpath:notifications/recipients.sql").build();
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

    record Audience(String target, List<Integer> recipients) {}

    static Stream<Audience> audiences() {
        return Stream.of(new Audience("all", List.of(7, 8, 9)), new Audience("role", List.of(7, 8)),
                new Audience("users", List.of(8)));
    }

    @ParameterizedTest
    @MethodSource("audiences")
    void broadcastsOnlyToMatchingAccounts(Audience audience, @Autowired JdbcTemplate jdbc) throws Exception {
        mvc.perform(post("/api/admin/notifications").with(user("teacher9").roles("admin"))
                        .requestAttr("id", 9).contentType(MediaType.APPLICATION_JSON).content("""
                            {"title":" 课堂提醒 ","content":" 请复习 ","type":" ",
                             "targetType":"%s","targetRole":"user","userIds":[8,8,404]}
                            """.formatted(audience.target())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.sentCount").value(audience.recipients().size()));
        assertEquals(audience.recipients(), jdbc.queryForList("""
                SELECT account_id FROM db_notification WHERE title = '课堂提醒' AND content = '请复习'
                AND type = 'system' AND link IS NULL AND is_read = FALSE ORDER BY account_id
                """, Integer.class));
    }

    private void assertUnread(int accountId, int count) throws Exception {
        mvc.perform(asAccount(accountId, get(BASE + "/unread-count")))
                .andExpect(status().isOk()).andExpect(content().json("""
                        {"code":200,"data":{"count":%d},"message":"success"}
                        """.formatted(count), JsonCompareMode.STRICT));
    }
}
