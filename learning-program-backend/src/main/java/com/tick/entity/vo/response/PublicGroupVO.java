package com.tick.entity.vo.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 公开小组列表项。不含邀请码，非成员只能通过申请加入。
 * joined / pending 描述当前用户与该小组的关系，便于前端决定按钮状态。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PublicGroupVO {
    private Integer id;
    private String name;
    private Integer ownerId;
    private String ownerName;
    private Integer memberCount;
    private Boolean joinApproval;
    private LocalDateTime createdAt;
    private Boolean joined;
    private Boolean pending;
}
