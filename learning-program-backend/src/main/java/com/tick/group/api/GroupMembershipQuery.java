package com.tick.group.api;

/** 只暴露当前成员资格，不向调用方传递成员记录。 */
public interface GroupMembershipQuery {
    boolean isMember(Integer groupId, Integer accountId);
}
