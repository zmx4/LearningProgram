package com.tick.incentive.web;

import com.tick.contracts.LearningActivityRecorded;
import com.tick.incentive.api.AccountPointsService;
import com.tick.incentive.internal.CheckInService;
import com.tick.support.ContractDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "learning.mail.queue.enabled=false")
@Import(ContractDatabase.class)
@RecordApplicationEvents
@Transactional
@WithMockUser(roles = "user")
class CheckInContractTest {
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void repeatedCheckInAwardsTheStreakAndPublishesOnce(@Autowired JdbcTemplate jdbc,
                                                         @Autowired ApplicationEvents events) throws Exception {
        LocalDate today = LocalDate.now();
        jdbc.update("INSERT INTO db_check_in(account_id, checkin_date, points, streak) VALUES (7, ?, 2, 2)",
                today.minusDays(1));
        jdbc.update("INSERT INTO db_account_points(account_id, total_points) VALUES (7, 12)");
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/check-in").requestAttr("id", 7))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data.id").isNumber()).andExpect(jsonPath("$.data.accountId").value(7))
                    .andExpect(jsonPath("$.data.checkinDate").value(today.toString()))
                    .andExpect(jsonPath("$.data.streak").value(3)).andExpect(jsonPath("$.data.points").value(3));
        }
        mvc.perform(get("/api/points").requestAttr("id", 7)).andExpect(jsonPath("$.data.totalPoints").value(15));
        mvc.perform(get("/api/points").requestAttr("id", 8)).andExpect(jsonPath("$.data.totalPoints").value(0));
        assertEquals(List.of(new LearningActivityRecorded(7)), events.stream(LearningActivityRecorded.class).toList());
    }

    @Test
    void calendarKeepsDatesAscendingAndRecordsDescending(@Autowired JdbcTemplate jdbc) throws Exception {
        jdbc.update("""
                INSERT INTO db_check_in(account_id, checkin_date, points, streak) VALUES
                (7, '2024-02-01', 1, 1), (7, '2024-02-29', 2, 2), (7, '2024-03-01', 3, 3), (8, '2024-02-28', 1, 1)
                """);
        mvc.perform(get("/api/check-in?year=2024&month=2").requestAttr("id", 7))
                .andExpect(jsonPath("$.data.dates[0]").value("2024-02-01"))
                .andExpect(jsonPath("$.data.dates[1]").value("2024-02-29"))
                .andExpect(jsonPath("$.data.records[0].date").value("2024-02-29"))
                .andExpect(jsonPath("$.data.checkInCount").value(2))
                .andExpect(jsonPath("$.data.monthPoints").value(3));
        mvc.perform(get("/api/check-in?year=2024&month=13").requestAttr("id", 7))
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void failedPointsWriteRollsBackCheckIn(@Autowired CheckInService checkIns, @Autowired JdbcTemplate jdbc,
                                           @Autowired ApplicationEvents events) {
        jdbc.update("INSERT INTO db_account_points(account_id, total_points) VALUES (77, ?)", Integer.MAX_VALUE);
        try {
            assertThrows(org.springframework.dao.DataAccessException.class, () -> checkIns.checkIn(77));
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM db_check_in WHERE account_id=77", Integer.class));
            assertEquals(0, events.stream(LearningActivityRecorded.class).count());
        } finally {
            jdbc.update("DELETE FROM db_account_points WHERE account_id=77");
        }
    }

    @Test
    void invalidRewardsLeaveBalanceUnchanged(@Autowired AccountPointsService points) {
        points.addPoints(7, 4);
        assertThrows(IllegalArgumentException.class, () -> points.addPoints(7, 0));
        assertThrows(IllegalArgumentException.class, () -> points.addPoints(7, -1));
        assertEquals(4, points.getTotalPoints(7));
    }
}
