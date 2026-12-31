package com.tick.course.api;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 课程学习进度事实查询：向小组任务结算提供成员在课程中的章节覆盖情况，由调用方判断是否完成。
 */
public interface CourseProgressQuery {
    /**
     * 某成员在某课程下的章节学习覆盖。
     *
     * @param accountId       成员账号 ID
     * @param courseId        课程 ID
     * @param totalChapters   该课程章节总数
     * @param studiedChapters 该成员在该课程下已有进度记录的章节数
     * @param lastStudiedAt   最近一次学习时间，无进度记录时为 null
     */
    record Coverage(Integer accountId, Integer courseId, int totalChapters, int studiedChapters,
                    LocalDateTime lastStudiedAt) {
    }

    /**
     * 批量查询成员在课程中的章节学习覆盖。返回仅包含至少有一条学习进度记录的 (成员, 课程) 组合；
     * 没有任何学习记录的成员不出现。任一集合为空时返回空列表，不查询数据库。
     */
    List<Coverage> coverage(Collection<Integer> accountIds, Collection<Integer> courseIds);
}
