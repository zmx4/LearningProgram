package com.tick.identity.internal;

import com.tick.identity.web.request.AdminBatchCreateVO;
import com.tick.identity.web.response.BatchCreateResultVO.BatchCreateError;
import com.tick.identity.web.response.BatchCreateResultVO;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 管理员批量操作实现。
 */
@PreAuthorize("hasRole('admin')")
@Service
public class AccountBatchServiceImpl implements AccountBatchService {
    private final AccountService accountService;

    public AccountBatchServiceImpl(AccountService accountService) {
        this.accountService = accountService;
    }

    @Override
    public BatchCreateResultVO createAccounts(AdminBatchCreateVO vo) {
        List<BatchCreateError> errors = new ArrayList<>();
        int created = 0;
        List<AdminBatchCreateVO.AccountItem> items = vo.accounts();
        for (int i = 0; i < items.size(); i++) {
            AdminBatchCreateVO.AccountItem item = items.get(i);
            String username = trim(item.username());
            String email = trim(item.email());
            String password = trim(item.password());
            String error = username.isEmpty() || email.isEmpty() || password.isEmpty()
                    ? "用户名、邮箱和密码不能为空"
                    : accountService.createAccount(username, email, password);
            if (error != null) {
                errors.add(new BatchCreateError(i, error));
            } else {
                created++;
            }
        }
        return new BatchCreateResultVO(created, errors.size(), errors);
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
