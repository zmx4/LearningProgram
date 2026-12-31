package com.tick.identity.web;

import com.alibaba.fastjson2.JSONObject;
import com.tick.identity.internal.AccountService;
import com.tick.identity.internal.TwoFactorService;
import com.tick.identity.internal.persistence.Account;
import com.tick.identity.web.request.TotpLoginVO;
import com.tick.utils.JwtUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.User;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LoginHandlerTest {

    private final JwtUtils jwtUtils = mock(JwtUtils.class);
    private final AccountService accountService = mock(AccountService.class);
    private final TwoFactorService twoFactorService = mock(TwoFactorService.class);
    private final LoginHandler handler = new LoginHandler(jwtUtils, accountService, twoFactorService);

    @Test
    void authenticationSuccessReturnsAccountAndToken() throws Exception {
        UserDetails user = User.withUsername("tick").password("{noop}123456").roles("user").build();
        Authentication authentication = mock(Authentication.class);
        Account account = new Account(1, "tick", "encoded", "tick@example.com", "user", new Date());
        Date expireTime = new Date(1_800_000_000_000L);
        HttpServletRequest request = mock(HttpServletRequest.class);
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(authentication.getPrincipal()).thenReturn(user);
        when(accountService.findAccountByUsernameOrEmail("tick")).thenReturn(account);
        when(twoFactorService.isEnabled(account)).thenReturn(false);
        when(jwtUtils.createJwt(user, 1, "tick")).thenReturn("jwt-token");
        when(jwtUtils.expireTime()).thenReturn(expireTime);

        handler.onAuthenticationSuccess(request, response, authentication);

        assertEquals("application/json;charset=utf-8", response.getContentType());
        JSONObject result = JSONObject.parseObject(response.getContentAsString());
        assertEquals(200, result.getIntValue("code"));
        assertEquals("success", result.getString("message"));
        JSONObject data = result.getJSONObject("data");
        assertEquals("tick", data.getString("username"));
        assertEquals("user", data.getString("role"));
        assertEquals("jwt-token", data.getString("token"));
        assertEquals(expireTime.getTime(), data.getDate("expireTime").getTime());
    }

    @Test
    void twoFactorLoginRequiresChallengeBeforeIssuingTheSameAuthorizationResponse() throws Exception {
        UserDetails user = User.withUsername("tick").password("encoded").roles("user").build();
        Authentication authentication = mock(Authentication.class);
        Account account = new Account(1, "tick", "encoded", "tick@example.com", "user", new Date());
        when(authentication.getPrincipal()).thenReturn(user);
        when(accountService.findAccountByUsernameOrEmail("tick")).thenReturn(account);
        when(twoFactorService.isEnabled(account)).thenReturn(true);
        when(twoFactorService.createLoginChallenge(1)).thenReturn("test-challenge");

        MockHttpServletResponse pending = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(mock(HttpServletRequest.class), pending, authentication);
        assertEquals(428, pending.getStatus());
        JSONObject challenge = JSONObject.parseObject(pending.getContentAsString());
        assertEquals(428, challenge.getIntValue("code"));
        assertEquals("test-challenge", challenge.getJSONObject("data").getString("challenge"));
        verifyNoInteractions(jwtUtils);

        TwoFactorLoginController controller = new TwoFactorLoginController(twoFactorService, handler);
        TotpLoginVO login = new TotpLoginVO();
        login.setChallenge("test-challenge");
        login.setCode("123456");
        MockHttpServletResponse denied = new MockHttpServletResponse();
        controller.login(login, denied);
        assertEquals(401, denied.getStatus());
        verifyNoInteractions(jwtUtils);

        when(twoFactorService.verifyLoginChallenge("test-challenge", 123456)).thenReturn(account);
        when(jwtUtils.createJwt(user, 1, "tick")).thenReturn("jwt-token");
        MockHttpServletResponse accepted = new MockHttpServletResponse();
        controller.login(login, accepted);
        JSONObject result = JSONObject.parseObject(accepted.getContentAsString());
        assertEquals(200, result.getIntValue("code"));
        assertEquals(1, result.getJSONObject("data").getIntValue("id"));
        assertEquals("jwt-token", result.getJSONObject("data").getString("token"));
    }

    @Test
    void authenticationFailureReturnsUnauthorizedResponse() throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationFailure(request, response, new BadCredentialsException("用户名或密码错误"));

        assertEquals("application/json;charset=utf-8", response.getContentType());
        assertEquals("{\"code\":401,\"data\":null,\"message\":\"用户名或密码错误\"}", response.getContentAsString());
    }
}
