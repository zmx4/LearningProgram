package com.tick.service.impl;

import com.tick.contracts.LearningActivityRecorded;
import com.tick.group.internal.event.GroupTaskPublishedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest(properties = "learning.mail.queue.enabled=false")
class GroupTaskSettlementTransactionTest {
    @TestConfiguration(proxyBeanMethods = false)
    static class TestDatabase {
        @Bean
        EmbeddedDatabase dataSource() {
            return new EmbeddedDatabaseBuilder().generateUniqueName(true)
                    .setType(EmbeddedDatabaseType.H2).setScriptEncoding("UTF-8")
                    .addScript("classpath:notifications/schema.sql")
                    .addScript("classpath:notifications/settlement.sql").build();
        }
    }

    @BeforeEach
    void resetAwards(@Autowired JdbcTemplate jdbc) {
        jdbc.update("DELETE FROM db_group_task_finish");
        jdbc.update("DELETE FROM db_notification WHERE account_id = 1");
        jdbc.update("UPDATE db_account_points SET total_points = 10 WHERE account_id = 2");
    }

    @Test
    void learningActivitySettlesOnlyTheAffectedAccountAfterCommit(
            @Autowired ApplicationEventPublisher events, @Autowired TransactionTemplate tx,
            @Autowired JdbcTemplate jdbc) {
        events.publishEvent(new LearningActivityRecorded(2));
        tx.executeWithoutResult(status -> events.publishEvent(new LearningActivityRecorded(3)));
        assertSettlement(jdbc, 0);
        tx.executeWithoutResult(status -> {
            events.publishEvent(new LearningActivityRecorded(2));
            assertSettlement(jdbc, 0);
        });
        assertSettlement(jdbc, 1);
    }

    @Test
    void rolledBackEventsDoNotSettleAndCommittedPublicationSettlesMembers(
            @Autowired ApplicationEventPublisher events, @Autowired TransactionTemplate tx,
            @Autowired JdbcTemplate jdbc) {
        tx.executeWithoutResult(status -> {
            events.publishEvent(new LearningActivityRecorded(2));
            events.publishEvent(new GroupTaskPublishedEvent(10, 5));
            status.setRollbackOnly();
        });
        assertSettlement(jdbc, 0);
        tx.executeWithoutResult(status -> {
            events.publishEvent(new GroupTaskPublishedEvent(10, 5));
            assertSettlement(jdbc, 0);
        });
        assertSettlement(jdbc, 1);
    }

    @Test
    void notificationFailureRollsBackFinishAndPointsThenRetryRewardsOnce(
            @Autowired GroupTaskSettlementService settlement, @Autowired JdbcTemplate jdbc) {
        jdbc.execute("ALTER TABLE db_notification ADD CONSTRAINT reject_owner CHECK (account_id <> 1)");
        assertThrows(DataIntegrityViolationException.class, () -> settlement.settleForAccount(2));
        assertSettlement(jdbc, 0);

        jdbc.execute("ALTER TABLE db_notification DROP CONSTRAINT reject_owner");
        settlement.settleForAccount(2);
        settlement.settleForAccount(2);
        assertSettlement(jdbc, 1);
    }

    private void assertSettlement(JdbcTemplate jdbc, int awards) {
        assertEquals(awards, jdbc.queryForObject("SELECT COUNT(*) FROM db_group_task_finish", Integer.class));
        assertEquals(10 + awards, jdbc.queryForObject(
                "SELECT total_points FROM db_account_points WHERE account_id = 2", Integer.class));
        assertEquals(awards, jdbc.queryForObject("""
                SELECT COUNT(*) FROM db_notification WHERE account_id = 1 AND type = 'group_task_finished'
                AND link = '/groups/10' AND is_read = FALSE
                """, Integer.class));
    }
}
