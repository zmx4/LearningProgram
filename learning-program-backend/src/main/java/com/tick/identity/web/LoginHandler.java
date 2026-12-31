package com.tick.identity.web;

import com.tick.entity.RestBean;
import com.tick.identity.internal.AccountService;
import com.tick.identity.internal.TwoFactorService;
import com.tick.identity.internal.persistence.Account;
import com.tick.identity.web.response.AuthorizeVO;
import com.tick.identity.web.response.LoginChallengeVO;
import com.tick.utils.JwtUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.PrintWriter;

/** 普通登录和两步验证共用同一个授权响应。 */
@Component
public class LoginHandler implements AuthenticationSuccessHandler, AuthenticationFailureHandler, LogoutSuccessHandler {
    private final JwtUtils jwtUtils;
    private final AccountService accountService;
    private final TwoFactorService twoFactorService;

    public LoginHandler(JwtUtils jwtUtils, AccountService accountService, TwoFactorService twoFactorService) {
        this.jwtUtils = jwtUtils;
        this.accountService = accountService;
        this.twoFactorService = twoFactorService;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        @NonNull HttpServletResponse response,
                                        @NonNull Authentication authentication) throws IOException {
        // 不带 charset 时 Servlet 容器按 ISO-8859-1 编码响应体，中文会变成问号
        response.setContentType("application/json;charset=utf-8");
        User user = (User) authentication.getPrincipal();
        assert user != null;
        Account account = accountService.findAccountByUsernameOrEmail(user.getUsername());
        if (twoFactorService.isEnabled(account)) {
            response.setStatus(428);
            String challenge = twoFactorService.createLoginChallenge(account.getId());
            response.getWriter().write(RestBean.failure(428, new LoginChallengeVO(challenge),
                    "请输入两步验证码").asJsonString());
            return;
        }
        writeAuthorization(response, account);
    }

    void writeAuthorization(HttpServletResponse response, Account account) throws IOException {
        User details = (User) User.withUsername(account.getUsername())
                .password(account.getPassword())
                .roles(account.getRole())
                .build();
        String token = jwtUtils.createJwt(details, account.getId(), account.getUsername());
        AuthorizeVO authorizeVO = new AuthorizeVO();
        authorizeVO.setId(account.getId());
        authorizeVO.setRole(account.getRole());
        authorizeVO.setUsername(account.getUsername());
        authorizeVO.setExpireTime(jwtUtils.expireTime());
        authorizeVO.setToken(token);
        response.getWriter().write(RestBean.success(authorizeVO).asJsonString());
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request,
                                        @NonNull HttpServletResponse response,
                                        @NonNull AuthenticationException exception) throws IOException {
        response.setContentType("application/json;charset=utf-8");
        response.getWriter().write(RestBean.unauthorized(exception.getMessage()).asJsonString());
    }

    @Override
    public void onLogoutSuccess(@NonNull HttpServletRequest request,
                                @NonNull HttpServletResponse response,
                                @Nullable Authentication authentication) throws IOException {
        response.setContentType("application/json;charset=utf-8");
        PrintWriter writer = response.getWriter();
        String authorization = request.getHeader("Authorization");
        if (jwtUtils.invalidateToken(authorization)) {
            writer.write(RestBean.success(new AuthorizeVO()).asJsonString());
        } else {
            writer.write(RestBean.failure(400, "退出登录失败").asJsonString());
        }
    }
}
