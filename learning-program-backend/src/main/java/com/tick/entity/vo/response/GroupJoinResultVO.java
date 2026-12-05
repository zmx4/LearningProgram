package com.tick.entity.vo.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 加入小组的结果。status = joined 表示已入组；status = pending 表示小组开启了加入审核，
 * 申请已提交、等待组长审批，此时 group.role 为空。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GroupJoinResultVO {
    public static final String STATUS_JOINED = "joined";
    public static final String STATUS_PENDING = "pending";

    private String status;
    private StudyGroupVO group;
}
