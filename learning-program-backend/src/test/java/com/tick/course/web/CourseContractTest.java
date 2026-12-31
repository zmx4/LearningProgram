package com.tick.course.web;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "learning.mail.queue.enabled=false")
@Import(ContractDatabase.class)
@RecordApplicationEvents
@Transactional
@WithMockUser(roles = "user")
class CourseContractTest {
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void courseDetailKeepsQuestionSetBindingOrderAndCounts() throws Exception {
        mvc.perform(get("/api/courses/1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.title").value("Java 入门"))
                .andExpect(jsonPath("$.data.rewardPoints").value(10))
                .andExpect(jsonPath("$.data.chapters.length()").value(2))
                .andExpect(jsonPath("$.data.chapters[0].id").value(11))
                .andExpect(jsonPath("$.data.chapters[0].title").value("第一章 基础"))
                .andExpect(jsonPath("$.data.chapters[1].id").value(12))
                .andExpect(jsonPath("$.data.questionSets.length()").value(2))
                .andExpect(jsonPath("$.data.questionSets[0].id").value(2))
                .andExpect(jsonPath("$.data.questionSets[0].questionCount").value(0))
                .andExpect(jsonPath("$.data.questionSets[1].id").value(1))
                .andExpect(jsonPath("$.data.questionSets[1].title").value("第一章练习"))
                .andExpect(jsonPath("$.data.questionSets[1].questionCount").value(2));

        mvc.perform(get("/api/courses/999"))
                .andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.message").value("课程不存在"));
    }

    @Test
    void guestOverviewListsCoursesWithoutProgress() throws Exception {
        mvc.perform(get("/api/courses/progress").with(anonymous()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.summary.ongoingCount").value(0))
                .andExpect(jsonPath("$.data.summary.completedCount").value(0))
                .andExpect(jsonPath("$.data.summary.weeklySeconds").value(0))
                .andExpect(jsonPath("$.data.courses.length()").value(2))
                .andExpect(jsonPath("$.data.courses[0].courseId").value(1))
                .andExpect(jsonPath("$.data.courses[0].status").value("not_started"))
                .andExpect(jsonPath("$.data.courses[0].studiedCount").value(0))
                .andExpect(jsonPath("$.data.courses[1].courseId").value(2));
    }

    @Test
    void recordStudyCompletesCourseAndAwardsRewardOnlyOnce(@Autowired JdbcTemplate jdbc,
                                                           @Autowired ApplicationEvents events) throws Exception {
        // 账号 7 已学完第一章，本次上报第二章后课程完成并首次发奖
        mvc.perform(post("/api/courses/1/progress").requestAttr("id", 7)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"chapterId\":12,\"durationSeconds\":120}"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.studiedCount").value(2))
                .andExpect(jsonPath("$.data.totalCount").value(2))
                .andExpect(jsonPath("$.data.status").value("completed"))
                .andExpect(jsonPath("$.data.awardedPoints").value(10));

        // 再次上报已完成课程的章节，进度照常累加但不再发奖
        mvc.perform(post("/api/courses/1/progress").requestAttr("id", 7)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"chapterId\":12,\"durationSeconds\":30}"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.status").value("completed"))
                .andExpect(jsonPath("$.data.awardedPoints").value(nullValue()));

        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM db_course_reward WHERE account_id = 7 AND course_id = 1", Integer.class));
        assertEquals(10, jdbc.queryForObject(
                "SELECT points FROM db_course_reward WHERE account_id = 7 AND course_id = 1", Integer.class));
        assertEquals(10, jdbc.queryForObject(
                "SELECT total_points FROM db_account_points WHERE account_id = 7", Integer.class));
        assertEquals(2, jdbc.queryForObject(
                "SELECT COUNT(*) FROM db_course_study_log WHERE account_id = 7 AND course_id = 1", Integer.class));
        assertEquals(2, events.stream(LearningActivityRecorded.class)
                .filter(event -> event.accountId().equals(7)).count());

        mvc.perform(get("/api/courses/1/progress").requestAttr("id", 7))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.studiedCount").value(2))
                .andExpect(jsonPath("$.data.status").value("completed"))
                .andExpect(jsonPath("$.data.studiedChapterIds[0]").value(11))
                .andExpect(jsonPath("$.data.studiedChapterIds[1]").value(12));

        mvc.perform(get("/api/courses/progress").requestAttr("id", 7))
                .andExpect(jsonPath("$.data.summary.ongoingCount").value(0))
                .andExpect(jsonPath("$.data.summary.completedCount").value(1))
                .andExpect(jsonPath("$.data.summary.weeklySeconds").value(150))
                .andExpect(jsonPath("$.data.courses[0].status").value("completed"))
                .andExpect(jsonPath("$.data.courses[0].totalSeconds").value(210))
                .andExpect(jsonPath("$.data.courses[0].completedAt").isNotEmpty());
    }

    @Test
    void recordStudyRejectsChapterOutsideCourse() throws Exception {
        mvc.perform(post("/api/courses/1/progress").requestAttr("id", 8)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"chapterId\":999}"))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("章节不属于该课程"));
    }

    @Test
    void adminCourseSaveValidatesQuestionSetsAndCoversBindings(@Autowired JdbcTemplate jdbc) throws Exception {
        String valid = """
                {"title":"Spring 实战","description":"Web 开发","icon":"leaf","sortOrder":5,"rewardPoints":20,
                 "chapters":[{"title":"第一章","content":"a"},{"title":"第二章","content":"b"}],
                 "questionSetIds":[1,2]}
                """;
        mvc.perform(post("/api/admin/courses").with(user("student7").roles("user"))
                        .contentType(MediaType.APPLICATION_JSON).content(valid))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/admin/courses").with(user("teacher9").roles("admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"坏课程\",\"questionSetIds\":[999]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("课程中包含不存在的题集"));

        MvcResult created = mvc.perform(post("/api/admin/courses").with(user("teacher9").roles("admin"))
                        .contentType(MediaType.APPLICATION_JSON).content(valid))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.title").value("Spring 实战"))
                .andExpect(jsonPath("$.data.chapterCount").value(2))
                .andExpect(jsonPath("$.data.questionSetIds[0]").value(1))
                .andExpect(jsonPath("$.data.questionSetIds[1]").value(2))
                .andExpect(jsonPath("$.data.chapters[0].title").value("第一章"))
                .andExpect(jsonPath("$.data.chapters[1].sortOrder").value(1))
                .andReturn();
        Integer courseId = JsonPath.read(created.getResponse().getContentAsString(), "$.data.id");
        Integer firstChapterId = JsonPath.read(created.getResponse().getContentAsString(),
                "$.data.chapters[0].id");

        // 更新只保留带已有 id 的章节并新增一章：旧第二章被删除，关联题集改为仅 2 且顺序保留
        String update = """
                {"title":"Spring 实战（修订）","rewardPoints":30,
                 "chapters":[{"id":%d,"title":"第一章 改","content":"a2"},{"title":"第三章","content":"c"}],
                 "questionSetIds":[2]}
                """.formatted(firstChapterId);
        mvc.perform(put("/api/admin/courses/" + courseId).with(user("teacher9").roles("admin"))
                        .contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.title").value("Spring 实战（修订）"))
                .andExpect(jsonPath("$.data.chapterCount").value(2))
                .andExpect(jsonPath("$.data.chapters[0].id").value(firstChapterId))
                .andExpect(jsonPath("$.data.chapters[0].title").value("第一章 改"))
                .andExpect(jsonPath("$.data.chapters[1].title").value("第三章"))
                .andExpect(jsonPath("$.data.questionSetIds.length()").value(1))
                .andExpect(jsonPath("$.data.questionSetIds[0]").value(2));
        assertEquals(0, jdbc.queryForObject(
                "SELECT sort_order FROM db_course_chapter WHERE id = ?", Integer.class, firstChapterId));
        assertEquals(2, jdbc.queryForObject(
                "SELECT COUNT(*) FROM db_course_chapter WHERE course_id = ?", Integer.class, courseId));

        // 学员学习记录绑定章节 id：已有章节原位更新后仍属于同一课程
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM db_course_chapter WHERE id = ?",
                Integer.class, firstChapterId));

        mvc.perform(delete("/api/admin/courses/" + courseId).with(user("teacher9").roles("admin")))
                .andExpect(jsonPath("$.code").value(200));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM db_course WHERE id = ?",
                Integer.class, courseId));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM db_course_chapter WHERE course_id = ?",
                Integer.class, courseId));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM db_course_question_set WHERE course_id = ?",
                Integer.class, courseId));

        mvc.perform(get("/api/admin/courses/" + courseId).with(user("teacher9").roles("admin")))
                .andExpect(jsonPath("$.code").value(404));

        assertFalse(jdbc.queryForList("SELECT id FROM db_course", Integer.class).isEmpty());
    }
}
