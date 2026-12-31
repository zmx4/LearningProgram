package com.tick.identity.internal;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tick.identity.api.AccountRecipients;
import com.tick.identity.internal.persistence.Account;
import com.tick.identity.internal.persistence.AccountMapper;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

@Service
@PreAuthorize("hasRole('admin')")
public class AccountRecipientsImpl implements AccountRecipients {
    private final AccountMapper mapper;

    public AccountRecipientsImpl(AccountMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<Integer> all() {
        return mapper.selectObjs(Wrappers.<Account>lambdaQuery().select(Account::getId));
    }

    @Override
    public List<Integer> byRole(String role) {
        return mapper.selectObjs(Wrappers.<Account>lambdaQuery().select(Account::getId).eq(Account::getRole, role));
    }

    @Override
    public List<Integer> byIds(Collection<Integer> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        return mapper.selectObjs(Wrappers.<Account>lambdaQuery().select(Account::getId).in(Account::getId, ids));
    }
}
