package com.tick.entity.vo.request;

import lombok.Data;

/**
 * 组长修改小组设置的请求：是否公开可见、加入是否需要审核。两个字段都必须显式给出。
 */
@Data
public class StudyGroupSettingsUpdateVO {
    private Boolean publicVisible;
    private Boolean joinApproval;
}
