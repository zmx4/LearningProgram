package com.tick.group.internal.task;

import com.tick.group.internal.persistence.GroupTaskItem;

import java.time.LocalDateTime;

/**
 * 单个任务项类型的完成判定策略。
 * 每个 item_type 对应一个实现，由 GroupTaskCompletionService 按类型分发。
 */
public interface GroupTaskItemJudge {
    String type();

    GroupTaskItemState judge(GroupTaskCompletionContext context, GroupTaskItem item,
                             Integer accountId, LocalDateTime taskCreatedAt);
}