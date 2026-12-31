package com.tick.identity.web;

import com.tick.audit.Audited;
import com.tick.entity.RestBean;
import com.tick.identity.internal.AccountBatchService;
import com.tick.identity.internal.AccountService;
import com.tick.identity.internal.persistence.Account;
import com.tick.identity.web.request.AdminBatchCreateVO;
import com.tick.identity.web.response.AdminUserVO;
import com.tick.identity.web.response.BatchCreateResultVO;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 管理员平台接口：用户列表、角色调整、删除、批量创建、随机密码重置。
 * 挂在 /api/admin 下，由 SecurityConfiguration 限定为 admin 角色。
 */
@PreAuthorize("hasRole('admin')")
@RestController
@RequestMapping("/api/admin")
public class AccountAdminController {
    private final AccountService accountService;
    private final AccountBatchService batchService;

    public AccountAdminController(AccountService accountService, AccountBatchService batchService) {
        this.accountService = accountService;
        this.batchService = batchService;
    }

    @GetMapping("/users")
    public RestBean<List<AdminUserVO>> users() {
        return RestBean.success(accountService.list().stream().map(AdminUserVO::from).toList());
    }

    @Audited(action = "ADMIN_UPDATE_ROLE", resourceType = "account",
            operatorIdExpression = "#currentId", resourceIdExpression = "#id")
    @PutMapping("/users/{id}/role")
    public RestBean<Void> updateRole(@PathVariable Integer id,
                                     @RequestBody Map<String, String> body,
                                     @RequestAttribute("id") Integer currentId) {
        String role = body.get("role");
        if (!Set.of("user", "admin").contains(role)) {
            return RestBean.failure(400, "角色只能是 user 或 admin");
        }
        if (currentId.equals(id) && !"admin".equals(role)) {
            return RestBean.failure(400, "不能移除当前管理员的管理员权限");
        }
        Account account = accountService.getById(id);
        if (account == null) {
            return RestBean.failure(404, "用户不存在");
        }
        account.setRole(role);
        accountService.updateById(account);
        return RestBean.success();
    }

    @Audited(action = "ADMIN_DELETE_USER", resourceType = "account",
            operatorIdExpression = "#currentId", resourceIdExpression = "#id")
    @DeleteMapping("/users/{id}")
    public RestBean<Void> deleteUser(@PathVariable Integer id,
                                     @RequestAttribute("id") Integer currentId) {
        if (currentId.equals(id)) {
            return RestBean.failure(400, "不能删除当前登录账号");
        }
        if (!accountService.removeById(id)) {
            return RestBean.failure(404, "用户不存在");
        }
        return RestBean.success();
    }

    @Audited(action = "ADMIN_RESET_PASSWORD", resourceType = "account",
            operatorIdExpression = "#currentId", resourceIdExpression = "#id")
    @PutMapping("/users/{id}/password")
    public RestBean<Map<String, String>> resetPassword(@PathVariable Integer id,
                                                       @RequestAttribute("id") Integer currentId) {
        Account account = accountService.getById(id);
        if (account == null) {
            return RestBean.failure(404, "用户不存在");
        }
        String newPassword = accountService.resetPassword(id);
        if (newPassword == null) {
            return RestBean.failure(500, "内部错误,请联系管理员");
        }
        return RestBean.success(Map.of(
                "username", account.getUsername(),
                "password", newPassword
        ));
    }

    @PostMapping("/users/batch")
    public RestBean<BatchCreateResultVO> createUsers(@Valid @RequestBody AdminBatchCreateVO vo) {
        return RestBean.success(batchService.createAccounts(vo));
    }
}
