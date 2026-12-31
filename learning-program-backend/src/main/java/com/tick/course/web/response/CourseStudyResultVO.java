package com.tick.course.web.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 单次学习上报后的最新进度，用于前端更新当前课程的进度展示。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CourseStudyResultVO {
    private Integer studiedCount;
    private Integer totalCount;
    private String status;
    /** 本次上报后新发放的课程奖励积分，未发放时为 null */
    private Integer awardedPoints;
}
