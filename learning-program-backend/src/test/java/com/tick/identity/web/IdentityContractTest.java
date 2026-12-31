package com.tick.identity.web;

import com.tick.support.ContractDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "learning.mail.queue.enabled=false")
@Import(ContractDatabase.class)
@Transactional
class IdentityContractTest {
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void emailLoginUsesTheAccountUsernameAndKeepsTheAuthorizationFields(
            @Autowired PasswordEncoder encoder, @Autowired JdbcTemplate jdbc) throws Exception {
        jdbc.update("UPDATE db_account SET email=?, password=? WHERE id=7", "student@example.com",
                encoder.encode("test-login"));
        mvc.perform(post("/api/auth/login").param("username", "student@example.com").param("password", "test-login"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(7)).andExpect(jsonPath("$.data.username").value("student7"))
                .andExpect(jsonPath("$.data.role").value("user")).andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.expireTime").isNotEmpty()).andExpect(jsonPath("$.data.password").doesNotExist());
    }

    @Test
    void accountAdministrationAndBroadcastRemainAdminOnly() throws Exception {
        mvc.perform(get("/api/admin/users").with(user("student7").roles("user")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/notifications").with(user("student7").roles("user")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/users").with(user("teacher9").roles("admin")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].password").doesNotExist());
    }
}
