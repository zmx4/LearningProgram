package com.tick.assessment.web;

import com.tick.contracts.LearningActivityRecorded;
import com.tick.support.ContractDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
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
class AssessmentContractTest {
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void questionSetsExposeCountsAndKeepBindingOrder() throws Exception {
        mvc.perform(get("/api/question-sets"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].title").value("第一章练习"))
                .andExpect(jsonPath("$.data[0].questionCount").value(2))
                .andExpect(jsonPath("$.data[1].id").value(2))
                .andExpect(jsonPath("$.data[1].questionCount").value(0));

        mvc.perform(get("/api/question-sets/1"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.questions.length()").value(2))
                .andExpect(jsonPath("$.data.questions[0].id").value(2))
                .andExpect(jsonPath("$.data.questions[0].kind").value("blank"))
                .andExpect(jsonPath("$.data.questions[0].content.answer[0]").value("extends"))
                .andExpect(jsonPath("$.data.questions[1].id").value(1))
                .andExpect(jsonPath("$.data.questions[1].content.options[0].key").value("A"));
        mvc.perform(get("/api/question-sets/999")).andExpect(jsonPath("$.code").value(404));
    }

    @Test
    void knowledgeTestKeepsScoreSnapshotAndCleansDetail(@Autowired JdbcTemplate jdbc,
                                                         @Autowired ApplicationEvents events) throws Exception {
        String body = """
                {"typeId":1,"totalCount":4,"correctCount":3,"durationSeconds":42,
                 "detail":[{"questionId":1,"kind":"single","userAnswer":["A"],"correct":true},
                           {"questionId":null,"kind":"single","userAnswer":["A"],"correct":false},
                           {"questionId":2,"kind":"blank","userAnswer":[" extends "," "],"correct":true}]}
                """;
        mvc.perform(post("/api/tests/knowledge/results").requestAttr("id", 7)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.typeId").value(1))
                .andExpect(jsonPath("$.data.typeName").value("Java 基础"))
                .andExpect(jsonPath("$.data.wrongCount").value(1))
                .andExpect(jsonPath("$.data.score").value(75))
                .andExpect(jsonPath("$.data.detail.length()").value(2))
                .andExpect(jsonPath("$.data.detail[1].kind").value("blank"))
                .andExpect(jsonPath("$.data.detail[1].userAnswer.length()").value(1))
                .andExpect(jsonPath("$.data.detail[1].userAnswer[0]").value("extends"));
        assertEquals(75, jdbc.queryForObject(
                "SELECT score FROM db_test_record WHERE account_id = 7 AND category = 'knowledge'", Integer.class));
        assertEquals(1, events.stream(LearningActivityRecorded.class)
                .filter(event -> event.accountId().equals(7)).count());

        mvc.perform(get("/api/tests/knowledge/history").requestAttr("id", 7))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.summary.testCount").value(1))
                .andExpect(jsonPath("$.data.summary.averageScore").value(75.0))
                .andExpect(jsonPath("$.data.summary.totalQuestions").value(4))
                .andExpect(jsonPath("$.data.records[0].typeName").value("Java 基础"));
    }

    @Test
    void knowledgeTestAcceptsQuestionSetModeAndRejectsAmbiguousTarget() throws Exception {
        mvc.perform(post("/api/tests/knowledge/results").requestAttr("id", 7)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"setId\":1,\"totalCount\":2,\"correctCount\":2}"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.typeName").value("题集：第一章练习"))
                .andExpect(jsonPath("$.data.score").value(100));

        mvc.perform(post("/api/tests/knowledge/results").requestAttr("id", 7)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"typeId\":1,\"setId\":1,\"totalCount\":1,\"correctCount\":1}"))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("typeId 与 setId 只能传其一"));
    }

    @Test
    void wordTestSavesAndSummarizesHistory(@Autowired JdbcTemplate jdbc) throws Exception {
        mvc.perform(post("/api/tests/words/results").requestAttr("id", 7)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"source\":\"cet4\",\"totalCount\":2,\"correctCount\":1,\"durationSeconds\":15}"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.source").value("cet4"))
                .andExpect(jsonPath("$.data.score").value(50));
        mvc.perform(get("/api/tests/words/history").requestAttr("id", 7))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.summary.testCount").value(1))
                .andExpect(jsonPath("$.data.summary.averageScore").value(50.0))
                .andExpect(jsonPath("$.data.records[0].source").value("cet4"));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM db_test_record WHERE account_id = 7 AND category = 'word'", Integer.class));
    }

    @Test
    void adminQuestionBankStaysAdminOnlyAndValidatesContent() throws Exception {
        String invalid = "{\"typeId\":1,\"kind\":\"single\",\"content\":{\"stem\":\"无效题\",\"options\":[],\"answer\":[\"A\"]}}";
        String valid = "{\"typeId\":1,\"kind\":\"single\",\"content\":{\"stem\":\"HTTPS 默认端口？\",\"options\":[{\"key\":\"A\",\"text\":\"80\"},{\"key\":\"B\",\"text\":\"443\"}],\"answer\":[\"B\"],\"analysis\":\"HTTPS 默认 443\"}}";

        mvc.perform(post("/api/admin/test-questions").with(user("student7").roles("user"))
                        .contentType(MediaType.APPLICATION_JSON).content(valid))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/test-questions").with(user("teacher9").roles("admin"))
                        .contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("选择题至少需要 2 个选项"));
        mvc.perform(post("/api/admin/test-questions").with(user("teacher9").roles("admin"))
                        .contentType(MediaType.APPLICATION_JSON).content(valid))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.kind").value("single"))
                .andExpect(jsonPath("$.data.content.options.length()").value(2))
                .andExpect(jsonPath("$.data.content.answer[0]").value("B"));
    }

    @Test
    void dictionaryAndWordListsRemainReadableForGuests() throws Exception {
        mvc.perform(get("/api/dictionary").param("word", "apple").with(anonymous()))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.word").value("apple"));
        mvc.perform(get("/api/dictionary/missing").with(anonymous()))
                .andExpect(jsonPath("$.code").value(404));
        mvc.perform(get("/api/dictionary/cet4").param("count", "2").with(anonymous()))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.length()").value(2));
        mvc.perform(get("/api/dictionary/cet6").with(anonymous()))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.length()").value(1));
    }
}
