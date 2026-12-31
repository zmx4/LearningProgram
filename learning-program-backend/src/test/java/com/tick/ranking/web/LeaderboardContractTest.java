package com.tick.ranking.web;

import com.tick.support.ContractDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"learning.mail.queue.enabled=false", "oss.enable=false"})
@Import(ContractDatabase.class)
@Transactional
@WithMockUser(roles = "user")
class LeaderboardContractTest {
    private static final String GROUP_BOARD = "/api/groups/10/leaderboard";
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context, @Autowired JdbcTemplate jdbc) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        // H2 将榜单 SQL 的列别名 value 视为关键字。
        jdbc.execute("SET NON_KEYWORDS VALUE");
        jdbc.update("INSERT INTO db_study_group_member VALUES (1,10,7,'member',NOW()), (2,10,8,'owner',NOW())");
        jdbc.update("INSERT INTO db_account_points (account_id,total_points) VALUES (7,10), (8,20), (9,30)");
        jdbc.update("INSERT INTO db_group_task_finish (group_id,account_id,task_id) VALUES (10,7,1), (11,7,2)");
    }

    @Test
    void groupBoardRequiresMembershipBeforeCheckingMetric() throws Exception {
        mvc.perform(get(GROUP_BOARD).with(anonymous())).andExpect(status().isUnauthorized());
        mvc.perform(get(GROUP_BOARD).requestAttr("id", 9).param("metric", "unknown"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.message").value("小组不存在或你不是小组成员"));
    }

    @Test
    void groupBoardKeepsMyRankOutsideLimitAndScopesTasks() throws Exception {
        mvc.perform(get(GROUP_BOARD).requestAttr("id", 7).param("limit", "1"))
                .andExpect(jsonPath("$.data.metric").value("points"))
                .andExpect(jsonPath("$.data.rankedUsers").value(2))
                .andExpect(jsonPath("$.data.entries.length()").value(1))
                .andExpect(jsonPath("$.data.entries[0].username").value("student8"))
                .andExpect(jsonPath("$.data.me.rank").value(2));
        mvc.perform(get(GROUP_BOARD).requestAttr("id", 7).param("metric", "tasks"))
                .andExpect(jsonPath("$.data.limit").value(20))
                .andExpect(jsonPath("$.data.me.value").value(1));
    }

    @Test
    void studyAndCheckInBoardsOnlyAggregateGroupMembers(@Autowired JdbcTemplate jdbc) throws Exception {
        jdbc.update("""
                INSERT INTO db_course_study_log (account_id, course_id, chapter_id, duration_seconds, created_at)
                VALUES (7,1,11,60,NOW()), (7,1,12,30,NOW()), (9,1,11,120,NOW())
                """);
        jdbc.update("""
                INSERT INTO db_check_in (account_id, checkin_date, points, streak)
                VALUES (7,'2026-12-01',1,1), (7,'2026-12-02',1,2), (9,'2026-12-01',1,1)
                """);
        mvc.perform(get(GROUP_BOARD).requestAttr("id", 7).param("metric", "study"))
                .andExpect(jsonPath("$.data.rankedUsers").value(1))
                .andExpect(jsonPath("$.data.me.value").value(90));
        mvc.perform(get(GROUP_BOARD).requestAttr("id", 7).param("metric", "check-in"))
                .andExpect(jsonPath("$.data.rankedUsers").value(1))
                .andExpect(jsonPath("$.data.me.value").value(2));
    }

    @Test
    void globalBoardAndMetricsRemainAvailable() throws Exception {
        mvc.perform(get("/api/leaderboard/metrics")).andExpect(jsonPath("$.data.length()").value(3));
        mvc.perform(get("/api/leaderboard").requestAttr("id", 7))
                .andExpect(jsonPath("$.data.rankedUsers").value(3))
                .andExpect(jsonPath("$.data.me.rank").value(3));
    }
}
