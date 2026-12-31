package com.tick.course.web.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 课程详情：章节按 sort_order 排列，questionSets 为挂载的练习题集（按课程内顺序）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CourseDetailVO {
    private Integer id;
    private String title;
    private String description;
    private String icon;
    /** 完成课程可获得的奖励积分，0 表示不奖励 */
    private Integer rewardPoints;
    private List<CourseQuestionSetVO> questionSets;
    private List<CourseChapterVO> chapters;
}
