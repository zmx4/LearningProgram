package com.tick.course.web;

import com.tick.entity.RestBean;
import com.tick.course.web.request.CourseStudyRecordVO;
import com.tick.course.web.response.CourseDetailVO;
import com.tick.course.web.response.CourseProgressOverviewVO;
import com.tick.course.web.response.CourseStudyProgressVO;
import com.tick.course.web.response.CourseStudyResultVO;
import com.tick.course.internal.CourseProgressService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 课程学习进度接口。登录用户可查看课程与自己的进度，并上报章节学习记录。
 */
@RestController
@RequestMapping("/api/courses")
public class CourseProgressController {
    private final CourseProgressService courseProgressService;

    public CourseProgressController(CourseProgressService courseProgressService) {
        this.courseProgressService = courseProgressService;
    }

    /**
     * 学习总览。主界面支持游客浏览：未登录时请求上没有 id 属性，accountId 为 null，
     * 服务层返回全部课程（未开始）与零值统计；已登录用户经 JWT 过滤器注入 id，照常返回个人数据。
     */
    @GetMapping("/progress")
    public RestBean<CourseProgressOverviewVO> overview(
            @RequestAttribute(value = "id", required = false) Integer accountId) {
        return RestBean.success(courseProgressService.getOverview(accountId));
    }

    @GetMapping("/{courseId}")
    public RestBean<CourseDetailVO> detail(@PathVariable Integer courseId) {
        CourseDetailVO detail = courseProgressService.getCourseDetail(courseId);
        if (detail == null) {
            return RestBean.failure(404, "课程不存在");
        }
        return RestBean.success(detail);
    }

    @GetMapping("/{courseId}/progress")
    public RestBean<CourseStudyProgressVO> courseProgress(@PathVariable Integer courseId,
                                                          @RequestAttribute("id") Integer accountId) {
        CourseStudyProgressVO progress = courseProgressService.getCourseProgress(accountId, courseId);
        if (progress == null) {
            return RestBean.failure(404, "课程不存在");
        }
        return RestBean.success(progress);
    }

    @PostMapping("/{courseId}/progress")
    public RestBean<CourseStudyResultVO> record(@PathVariable Integer courseId,
                                                @RequestBody CourseStudyRecordVO vo,
                                                @RequestAttribute("id") Integer accountId) {
        return RestBean.success(courseProgressService.recordStudy(accountId, courseId, vo));
    }
}
