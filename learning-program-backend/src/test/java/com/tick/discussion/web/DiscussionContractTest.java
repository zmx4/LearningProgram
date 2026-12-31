package com.tick.discussion.web;

import com.jayway.jsonpath.JsonPath;
import com.tick.support.ContractDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "learning.mail.queue.enabled=false")
@Import(ContractDatabase.class)
@Transactional
@WithMockUser(roles = "user")
class DiscussionContractTest {
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void listDetailAndCommentsResolveAuthors() throws Exception {
        mvc.perform(get("/api/discussions").param("page", "1").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(1))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(2))
                .andExpect(jsonPath("$.data.items[0].authorName").value("student8"))
                .andExpect(jsonPath("$.data.items[0].summary").value("欢迎分享"));

        mvc.perform(get("/api/discussions/1"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.title").value("如何学习 Java"))
                .andExpect(jsonPath("$.data.content").value("第一行\n第二行"))
                .andExpect(jsonPath("$.data.authorName").value("student7"))
                .andExpect(jsonPath("$.data.commentCount").value(1));

        mvc.perform(get("/api/discussions/1/comments"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].authorName").value("student8"))
                .andExpect(jsonPath("$.data[0].content").value("建议先看官方教程"));

        mvc.perform(get("/api/discussions/999")).andExpect(jsonPath("$.code").value(404));
        mvc.perform(get("/api/discussions/999/comments")).andExpect(jsonPath("$.code").value(404));
        mvc.perform(get("/api/discussions").with(anonymous())).andExpect(status().isUnauthorized());
    }

    @Test
    void commentNotifiesPostAuthorOnlyWhenNotSelf(@Autowired JdbcTemplate jdbc) throws Exception {
        mvc.perform(post("/api/discussions/1/comments").requestAttr("id", 8)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\" 很有帮助 \"}"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.authorId").value(8))
                .andExpect(jsonPath("$.data.authorName").value("student8"))
                .andExpect(jsonPath("$.data.content").value("很有帮助"));

        assertEquals(2, jdbc.queryForObject(
                "SELECT comment_count FROM db_discussion_post WHERE id = 1", Integer.class));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM db_notification WHERE account_id = 7 AND type = 'discussion'",
                Integer.class));
        assertEquals("student8 评论了你的文章《如何学习 Java》：很有帮助", jdbc.queryForObject(
                "SELECT content FROM db_notification WHERE account_id = 7 AND type = 'discussion'", String.class));
        assertEquals("/discussions/1", jdbc.queryForObject(
                "SELECT link FROM db_notification WHERE account_id = 7 AND type = 'discussion'", String.class));
        assertEquals(Boolean.FALSE, jdbc.queryForObject(
                "SELECT is_read FROM db_notification WHERE account_id = 7 AND type = 'discussion'", Boolean.class));

        // 作者评论自己的文章只累加计数，不产生通知
        mvc.perform(post("/api/discussions/1/comments").requestAttr("id", 7)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"补充说明\"}"))
                .andExpect(jsonPath("$.code").value(200));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM db_notification WHERE account_id = 7 AND type = 'discussion'",
                Integer.class));
        assertEquals(3, jdbc.queryForObject(
                "SELECT comment_count FROM db_discussion_post WHERE id = 1", Integer.class));

        mvc.perform(post("/api/discussions/999/comments").requestAttr("id", 7)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"x\"}"))
                .andExpect(jsonPath("$.code").value(404));
        mvc.perform(post("/api/discussions/1/comments").requestAttr("id", 7)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"  \"}"))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("评论内容不能为空"));
    }

    @Test
    void postAndCommentDeletionEnforceAuthorOrAdmin(@Autowired JdbcTemplate jdbc) throws Exception {
        MvcResult created = mvc.perform(post("/api/discussions").requestAttr("id", 7)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" 新帖 \",\"content\":\" 正文 \"}"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.title").value("新帖"))
                .andExpect(jsonPath("$.data.authorName").value("student7"))
                .andExpect(jsonPath("$.data.commentCount").value(0))
                .andReturn();
        Integer postId = JsonPath.read(created.getResponse().getContentAsString(), "$.data.id");

        // 非作者且非管理员不能删除
        mvc.perform(delete("/api/discussions/1").requestAttr("id", 8))
                .andExpect(jsonPath("$.code").value(403));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM db_discussion_post WHERE id = 1", Integer.class));

        // 作者可删除自己的文章
        mvc.perform(delete("/api/discussions/" + postId).requestAttr("id", 7))
                .andExpect(jsonPath("$.code").value(200));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM db_discussion_post WHERE id = ?", Integer.class, postId));

        // 管理员可删除他人文章，评论随外键级联删除
        mvc.perform(delete("/api/discussions/1").requestAttr("id", 9).with(user("teacher9").roles("admin")))
                .andExpect(jsonPath("$.code").value(200));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM db_discussion_post WHERE id = 1", Integer.class));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM db_discussion_comment WHERE post_id = 1", Integer.class));

        mvc.perform(delete("/api/discussions/999").requestAttr("id", 7))
                .andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.message").value("文章不存在"));

        // 评论删除：其他普通用户被拒，作者本人允许并回减计数
        MvcResult comment = mvc.perform(post("/api/discussions/2/comments").requestAttr("id", 7)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"收藏了\"}"))
                .andExpect(jsonPath("$.code").value(200)).andReturn();
        Integer commentId = JsonPath.read(comment.getResponse().getContentAsString(), "$.data.id");

        mvc.perform(delete("/api/discussions/2/comments/" + commentId).requestAttr("id", 8))
                .andExpect(jsonPath("$.code").value(403));
        assertConsistency(jdbc, 2, 1, commentId);

        mvc.perform(delete("/api/discussions/2/comments/" + commentId).requestAttr("id", 7))
                .andExpect(jsonPath("$.code").value(200));
        assertEquals(0, jdbc.queryForObject(
                "SELECT comment_count FROM db_discussion_post WHERE id = 2", Integer.class));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM db_discussion_comment WHERE id = ?", Integer.class, commentId));

        // 管理员可删除他人评论
        MvcResult another = mvc.perform(post("/api/discussions/2/comments").requestAttr("id", 7)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"再评一条\"}"))
                .andExpect(jsonPath("$.code").value(200)).andReturn();
        Integer anotherId = JsonPath.read(another.getResponse().getContentAsString(), "$.data.id");
        mvc.perform(delete("/api/discussions/2/comments/" + anotherId).requestAttr("id", 9)
                        .with(user("teacher9").roles("admin")))
                .andExpect(jsonPath("$.code").value(200));
        assertEquals(0, jdbc.queryForObject(
                "SELECT comment_count FROM db_discussion_post WHERE id = 2", Integer.class));

        mvc.perform(delete("/api/discussions/2/comments/999").requestAttr("id", 7))
                .andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.message").value("评论不存在"));
    }

    @Test
    void postValidationRejectsEmptyFields() throws Exception {
        mvc.perform(post("/api/discussions").requestAttr("id", 7)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\" \",\"content\":\"正文\"}"))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("标题不能为空"));
        mvc.perform(post("/api/discussions").requestAttr("id", 7)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"标题\",\"content\":\" \"}"))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("正文不能为空"));
    }

    private void assertConsistency(JdbcTemplate jdbc, int postId, int expectedCount, int commentId) {
        assertEquals(expectedCount, jdbc.queryForObject(
                "SELECT comment_count FROM db_discussion_post WHERE id = ?", Integer.class, postId));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM db_discussion_comment WHERE id = ?", Integer.class, commentId));
    }
}
