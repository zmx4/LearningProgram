package com.tick.entity.vo.request;

import lombok.Data;

/**
 * 创建学习小组的请求。两个开关为空时按「私有 + 免审核」处理。
 */
@Data
public class StudyGroupCreateVO {
    private String name;
    private Boolean publicVisible;
    private Boolean joinApproval;
}
