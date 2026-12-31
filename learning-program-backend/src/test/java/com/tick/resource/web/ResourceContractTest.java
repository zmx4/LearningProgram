package com.tick.resource.web;

import com.jayway.jsonpath.JsonPath;
import com.tick.contracts.LearningActivityRecorded;
import com.tick.support.ContractDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "learning.mail.queue.enabled=false",
        "oss.enable=false",
        "learning.resources.upload-dir=target/test-resource-uploads"})
@Import(ContractDatabase.class)
@RecordApplicationEvents
@Transactional
@WithMockUser(roles = "user")
class ResourceContractTest {
    private static final Path UPLOAD_DIR = Paths.get("target/test-resource-uploads");

    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void listsKeepResourcesWithoutAnUploaderAlongsideNamedUploads(@Autowired JdbcTemplate jdbc) throws Exception {
        jdbc.update("UPDATE db_learning_resource SET account_id = NULL, visible = TRUE WHERE id = 2");
        for (String url : new String[]{"/api/resources", "/api/admin/resources"}) {
            mvc.perform(get(url).requestAttr("id", 9).with(user("teacher9").roles("admin")))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200))
                    .andExpect(jsonPath("$.data[0].id").value(2))
                    .andExpect(jsonPath("$.data[0].uploaderName").isEmpty())
                    .andExpect(jsonPath("$.data[1].id").value(1))
                    .andExpect(jsonPath("$.data[1].uploaderName").value("teacher9"));
        }
    }

    @Test
    void uploadDownloadAndVisibilityKeepAccessLogAndEvent(@Autowired JdbcTemplate jdbc,
                                                          @Autowired ApplicationEvents events) throws Exception {
        byte[] content = "hello".getBytes(StandardCharsets.UTF_8);
        MvcResult uploaded = mvc.perform(multipart("/api/admin/resources")
                        .file(new MockMultipartFile("file", "notes.txt", "text/plain", content))
                        .param("title", "课堂笔记").param("visible", "true")
                        .requestAttr("id", 9).with(user("teacher9").roles("admin")))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.title").value("课堂笔记"))
                .andExpect(jsonPath("$.data.fileName").value("notes.txt"))
                .andExpect(jsonPath("$.data.uploaderName").value("teacher9"))
                .andExpect(jsonPath("$.data.visible").value(true))
                .andExpect(jsonPath("$.data.storage").value("local"))
                .andReturn();
        Integer resourceId = JsonPath.read(uploaded.getResponse().getContentAsString(), "$.data.id");
        String storedName = jdbc.queryForObject(
                "SELECT stored_name FROM db_learning_resource WHERE id = ?", String.class, resourceId);
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM db_learning_resource WHERE id = ?",
                Integer.class, resourceId));

        // 学员端只列出可见资源，按上传时间倒序；管理端列表包含隐藏资源
        mvc.perform(get("/api/resources").requestAttr("id", 8))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].id").value(resourceId))
                .andExpect(jsonPath("$.data[1].id").value(1));
        mvc.perform(get("/api/admin/resources").with(user("teacher9").roles("admin")))
                .andExpect(jsonPath("$.data.length()").value(3));

        // 下载写入访问流水并发布学习事件；重复下载只刷新同一行
        MvcResult download = mvc.perform(get("/api/resources/" + resourceId + "/download").requestAttr("id", 8))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("notes.txt")))
                .andReturn();
        assertArrayEquals(content, download.getResponse().getContentAsByteArray());
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM db_resource_access_log WHERE account_id = 8 AND resource_id = ?",
                Integer.class, resourceId));
        assertEquals(1, events.stream(LearningActivityRecorded.class)
                .filter(event -> event.accountId().equals(8)).count());

        mvc.perform(get("/api/resources/" + resourceId + "/download").requestAttr("id", 8))
                .andExpect(status().isOk());
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM db_resource_access_log WHERE resource_id = ?", Integer.class, resourceId));
        assertEquals(2, events.stream(LearningActivityRecorded.class)
                .filter(event -> event.accountId().equals(8)).count());

        // 设为隐藏后普通用户按不存在处理且不写访问记录，管理员仍可下载
        mvc.perform(put("/api/admin/resources/" + resourceId).with(user("teacher9").roles("admin"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"visible\":false}"))
                .andExpect(jsonPath("$.code").value(200));
        mvc.perform(get("/api/resources/" + resourceId + "/download").requestAttr("id", 8))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.message").value("资源不存在"));
        mvc.perform(get("/api/resources").requestAttr("id", 8))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(1));
        mvc.perform(get("/api/resources/" + resourceId + "/download").requestAttr("id", 9)
                        .with(user("teacher9").roles("admin")))
                .andExpect(status().isOk());
        // 隐藏后普通用户下载被按不存在拒绝，账号 8 的访问记录没有增加
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM db_resource_access_log WHERE account_id = 8", Integer.class));

        // 删除资源同时清理元信息与磁盘文件
        mvc.perform(delete("/api/admin/resources/" + resourceId).with(user("teacher9").roles("admin")))
                .andExpect(jsonPath("$.code").value(200));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM db_learning_resource WHERE id = ?", Integer.class, resourceId));
        assertFalse(Files.exists(UPLOAD_DIR.resolve(storedName)));
    }

    @Test
    void missingFileAndHiddenResourceNeverTouchAccessLog(@Autowired JdbcTemplate jdbc) throws Exception {
        mvc.perform(get("/api/resources/1/download").requestAttr("id", 8))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.message").value("资源文件已丢失，请联系管理员"));
        mvc.perform(get("/api/resources/2/download").requestAttr("id", 8))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.message").value("资源不存在"));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM db_resource_access_log", Integer.class));
    }

    @Test
    void adminResourceEndpointsStayAdminOnly() throws Exception {
        mvc.perform(get("/api/admin/resources").with(user("student7").roles("user")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/resources/storage").with(user("teacher9").roles("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.type").value("local"))
                .andExpect(jsonPath("$.data.objectStorageEnabled").value(false));
        mvc.perform(get("/api/resources").with(anonymous()))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/admin/resources/1").with(user("teacher9").roles("admin"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("visible 不能为空"));
    }
}
