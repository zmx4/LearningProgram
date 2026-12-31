package com.tick.security;

import com.tick.entity.RestBean;
import com.tick.identity.internal.AccountBatchService;
import com.tick.identity.internal.AccountBatchServiceImpl;
import com.tick.identity.internal.AccountService;
import com.tick.identity.internal.persistence.Account;
import com.tick.identity.web.AccountAdminController;
import com.tick.identity.web.request.AdminBatchCreateVO;
import com.tick.identity.web.response.BatchCreateResultVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SpringJUnitConfig(MethodAuthorizationTest.Config.class)
class MethodAuthorizationTest {

    @Autowired
    private AccountAdminController accountAdminController;

    @Autowired
    private AccountBatchService batchService;

    @Autowired
    private AccountService accountService;

    @BeforeEach
    void resetMocks() {
        reset(accountService);
    }

    @Test
    @WithMockUser(roles = "admin")
    void administratorCanInvokeProtectedControllerMethods() {
        Account account = mock(Account.class);
        when(account.getUsername()).thenReturn("target-user");
        when(accountService.getById(42)).thenReturn(account);
        when(accountService.resetPassword(42)).thenReturn("generated-password");

        RestBean<Map<String, String>> response = accountAdminController.resetPassword(42, 7);

        assertEquals(200, response.code());
        verify(accountService).resetPassword(42);
    }

    @Test
    @WithMockUser(roles = "user")
    void ordinaryUserCannotInvokeProtectedControllerMethods() {
        assertThrows(AccessDeniedException.class, () -> accountAdminController.resetPassword(42, 2));

        verifyNoInteractions(accountService);
    }

    @Test
    @WithAnonymousUser
    void anonymousUserCannotInvokeProtectedControllerMethods() {
        assertThrows(AccessDeniedException.class, () -> accountAdminController.resetPassword(42, null));

        verifyNoInteractions(accountService);
    }

    @Test
    @WithMockUser(roles = "admin")
    void administratorCanInvokeProtectedServiceMethods() {
        BatchCreateResultVO response = batchService.createAccounts(new AdminBatchCreateVO(List.of()));

        assertEquals(0, response.createdCount());
        assertTrue(AopUtils.isAopProxy(batchService));
    }

    @Test
    @WithMockUser(roles = "user")
    void ordinaryUserCannotInvokeProtectedServiceMethods() {
        assertThrows(AccessDeniedException.class,
                () -> batchService.createAccounts(new AdminBatchCreateVO(List.of())));

        verifyNoInteractions(accountService);
    }

    @Test
    void methodSecurityCreatesControllerAndServiceProxies() {
        assertTrue(AopUtils.isAopProxy(accountAdminController));
        assertTrue(AopUtils.isAopProxy(batchService));
    }

    @Configuration
    @EnableMethodSecurity
    static class Config {

        @Bean
        AccountService accountService() {
            return mock(AccountService.class);
        }

        @Bean
        AccountBatchService batchService(AccountService accountService) {
            return new AccountBatchServiceImpl(accountService);
        }

        @Bean
        AccountAdminController accountAdminController(AccountService accountService, AccountBatchService batchService) {
            return new AccountAdminController(accountService, batchService);
        }
    }
}
