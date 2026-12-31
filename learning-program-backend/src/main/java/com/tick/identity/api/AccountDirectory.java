package com.tick.identity.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** 账号展示信息。批量查询忽略空 ID、重复 ID 和不存在的账号。 */
public interface AccountDirectory {
    record DisplayAccount(Integer id, String username, String avatar) {}

    record MemberProfile(String username, String email, String bio, String avatar) {}

    Map<Integer, DisplayAccount> findByIds(Collection<Integer> ids);

    default DisplayAccount findById(Integer id) {
        return id == null ? null : findByIds(List.of(id)).get(id);
    }

    default Map<Integer, String> usernames(Collection<Integer> ids) {
        return findByIds(ids).values().stream()
                .collect(Collectors.toUnmodifiableMap(DisplayAccount::id, DisplayAccount::username));
    }

    /** 调用方须先确认当前用户有权查看成员详情。 */
    MemberProfile memberProfile(Integer id);

    boolean isAdmin(Integer id);
}
