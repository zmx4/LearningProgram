package com.tick.group.internal.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学习小组，对应 db_study_group。invite_code 为组长分享给组员的入群凭证。
 * public_visible 决定小组是否出现在公开列表，join_approval 决定加入是否需要组长审批。
 */
@Data
@TableName("db_study_group")
public class StudyGroup {
    @TableId(type = IdType.AUTO)
    private Integer id;
    private String name;
    @TableField("owner_id")
    private Integer ownerId;
    @TableField("invite_code")
    private String inviteCode;
    @TableField("public_visible")
    private Boolean publicVisible;
    @TableField("join_approval")
    private Boolean joinApproval;
    @TableField("created_at")
    private LocalDateTime createdAt;
}
