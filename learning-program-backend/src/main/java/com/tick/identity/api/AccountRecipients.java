package com.tick.identity.api;

import java.util.Collection;
import java.util.List;

/** 管理员筛选收件人，只返回存在的账号 ID。 */
public interface AccountRecipients {
    List<Integer> all();
    List<Integer> byRole(String role);
    List<Integer> byIds(Collection<Integer> ids);
}
