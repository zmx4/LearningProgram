package com.tick.group.internal.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 入组申请，对应 db_study_group_join_request。小组开启加入审核后，邀请码与公开申请
 * 都先落一条 pending 记录，组长同意后才写入成员表。
 * 每人每组只保留一行：被拒绝或退出后重新申请时把该行重置为 pending。
 */
@Data
@TableName("db_study_group_join_request")
public class StudyGroupJoinRequest {
    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_APPROVED = "approved";
    public static final String STATUS_REJECTED = "rejected";

    @TableId(type = IdType.AUTO)
    private Integer id;
    @TableField("group_id")
    private Integer groupId;
    @TableField("account_id")
    private Integer accountId;
    private String status;
    @TableField("created_at")
    private LocalDateTime createdAt;
    @TableField("decided_at")
    private LocalDateTime decidedAt;
}
