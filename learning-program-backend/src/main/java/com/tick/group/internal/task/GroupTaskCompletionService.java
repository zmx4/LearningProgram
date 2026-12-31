package com.tick.group.internal.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tick.assessment.api.AssessmentQuery;
import com.tick.course.api.CourseProgressQuery;
import com.tick.group.internal.persistence.GroupMemberVisit;
import com.tick.group.internal.persistence.GroupMemberVisitMapper;
import com.tick.group.internal.persistence.GroupTaskFinish;
import com.tick.group.internal.persistence.GroupTaskFinishMapper;
import com.tick.group.internal.persistence.GroupTaskItem;
import com.tick.group.internal.persistence.GroupTaskItemMapper;
import com.tick.group.internal.persistence.GroupTaskProgress;
import com.tick.group.internal.persistence.GroupTaskProgressMapper;
import com.tick.group.internal.persistence.StudyGroupMember;
import com.tick.group.internal.persistence.StudyGroupMessage;
import com.tick.resource.api.ResourceAccessQuery;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 学习任务完成判定：批量加载判定上下文，再按任务项类型交给对应的 GroupTaskItemJudge。
 */
@Component
public class GroupTaskCompletionService {
    private final GroupTaskItemMapper taskItemMapper;
    private final GroupTaskProgressMapper taskProgressMapper;
    private final GroupTaskFinishMapper taskFinishMapper;
    private final GroupMemberVisitMapper visitMapper;
    private final CourseProgressQuery courseProgressQuery;
    private final ResourceAccessQuery resourceAccessQuery;
    private final AssessmentQuery assessmentQuery;
    private final Map<String, GroupTaskItemJudge> judges;

    public GroupTaskCompletionService(GroupTaskItemMapper taskItemMapper,
                                      GroupTaskProgressMapper taskProgressMapper,
                                      GroupTaskFinishMapper taskFinishMapper,
                                      GroupMemberVisitMapper visitMapper,
                                      CourseProgressQuery courseProgressQuery,
                                      ResourceAccessQuery resourceAccessQuery,
                                      AssessmentQuery assessmentQuery,
                                      List<GroupTaskItemJudge> judges) {
        this.taskItemMapper = taskItemMapper;
        this.taskProgressMapper = taskProgressMapper;
        this.taskFinishMapper = taskFinishMapper;
        this.visitMapper = visitMapper;
        this.courseProgressQuery = courseProgressQuery;
        this.resourceAccessQuery = resourceAccessQuery;
        this.assessmentQuery = assessmentQuery;
        this.judges = judges.stream()
                .collect(Collectors.toUnmodifiableMap(GroupTaskItemJudge::type, Function.identity()));
    }

    public GroupTaskItemState state(GroupTaskCompletionContext context, GroupTaskItem item,
                                    Integer accountId, LocalDateTime taskCreatedAt,
                                    LocalDateTime memberJoinedAt) {
        if (memberJoinedAt != null && taskCreatedAt != null && memberJoinedAt.isAfter(taskCreatedAt)) {
            return new GroupTaskItemState(false, null);
        }
        GroupTaskItemJudge judge = judges.get(item.getItemType());
        if (judge == null) {
            return new GroupTaskItemState(false, null);
        }
        return judge.judge(context, item, accountId, taskCreatedAt);
    }

    /**
     * 批量加载一组任务的完成判定上下文，避免按项逐次查库。
     * 只统计本组成员、且只读取任务发布之后的资源访问与测试流水。
     */
    public GroupTaskCompletionContext loadContext(Integer groupId, List<StudyGroupMessage> tasks,
                                                  List<StudyGroupMember> members) {
        if (tasks.isEmpty()) {
            return GroupTaskCompletionContext.empty();
        }
        List<Integer> messageIds = tasks.stream().map(StudyGroupMessage::getId).toList();
        List<GroupTaskItem> items = taskItemMapper.selectList(
                new LambdaQueryWrapper<GroupTaskItem>()
                        .in(GroupTaskItem::getMessageId, messageIds)
                        .orderByAsc(GroupTaskItem::getSortOrder)
                        .orderByAsc(GroupTaskItem::getId));
        Map<Integer, List<GroupTaskItem>> itemsByMessage = items.stream()
                .collect(Collectors.groupingBy(GroupTaskItem::getMessageId));

        Map<String, LocalDateTime> manual = new HashMap<>();
        List<Integer> itemIds = items.stream().map(GroupTaskItem::getId).toList();
        if (!itemIds.isEmpty()) {
            for (GroupTaskProgress row : taskProgressMapper.selectList(
                    new LambdaQueryWrapper<GroupTaskProgress>()
                            .in(GroupTaskProgress::getItemId, itemIds))) {
                manual.put(row.getItemId() + "_" + row.getAccountId(), row.getCompletedAt());
            }
        }

        List<Integer> memberIds = members.stream().map(StudyGroupMember::getAccountId).toList();
        Map<String, LocalDateTime> finishes = new HashMap<>();
        if (!memberIds.isEmpty()) {
            for (GroupTaskFinish row : taskFinishMapper.selectList(
                    new LambdaQueryWrapper<GroupTaskFinish>()
                            .in(GroupTaskFinish::getTaskId, messageIds)
                            .in(GroupTaskFinish::getAccountId, memberIds))) {
                finishes.put(row.getTaskId() + "_" + row.getAccountId(), row.getCompletedAt());
            }
        }

        LocalDateTime taskWindowStart = tasks.stream()
                .map(StudyGroupMessage::getCreatedAt)
                .filter(Objects::nonNull)
                .min(LocalDateTime::compareTo)
                .orElse(null);

        Set<Integer> courseIds = items.stream()
                .filter(item -> GroupTaskItem.TYPE_COURSE.equals(item.getItemType()))
                .map(GroupTaskItem::getRefId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Integer, Long> chapterCounts = new HashMap<>();
        Map<String, GroupTaskCompletionContext.CourseStudy> studies = new HashMap<>();
        if (!courseIds.isEmpty() && !memberIds.isEmpty()) {
            for (CourseProgressQuery.Coverage coverage : courseProgressQuery.coverage(memberIds, courseIds)) {
                chapterCounts.put(coverage.courseId(), (long) coverage.totalChapters());
                studies.put(coverage.accountId() + "_" + coverage.courseId(),
                        new GroupTaskCompletionContext.CourseStudy(
                                coverage.studiedChapters(), coverage.lastStudiedAt()));
            }
        }

        Set<Integer> resourceIds = items.stream()
                .filter(item -> GroupTaskItem.TYPE_RESOURCE.equals(item.getItemType()))
                .map(GroupTaskItem::getRefId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<String, LocalDateTime> accesses = new HashMap<>();
        if (!resourceIds.isEmpty() && !memberIds.isEmpty()) {
            for (ResourceAccessQuery.Access access : resourceAccessQuery.latest(
                    memberIds, resourceIds, taskWindowStart)) {
                accesses.merge(access.accountId() + "_" + access.resourceId(), access.accessedAt(),
                        (a, b) -> a.isAfter(b) ? a : b);
            }
        }

        Map<Integer, LocalDateTime> visits = new HashMap<>();
        for (GroupMemberVisit visit : visitMapper.selectList(
                new LambdaQueryWrapper<GroupMemberVisit>()
                        .eq(GroupMemberVisit::getGroupId, groupId))) {
            visits.put(visit.getAccountId(), visit.getLastVisitAt());
        }

        Map<String, List<GroupTaskCompletionContext.TestScore>> wordTests = new HashMap<>();
        Set<String> wordSources = items.stream()
                .filter(item -> GroupTaskItem.TYPE_WORD_TEST.equals(item.getItemType()))
                .map(GroupTaskItem::getSource).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (!wordSources.isEmpty() && !memberIds.isEmpty()) {
            for (AssessmentQuery.Attempt attempt : assessmentQuery.wordAttempts(memberIds, wordSources, taskWindowStart)) {
                wordTests.computeIfAbsent(attempt.accountId() + "_" + attempt.source(),
                        key -> new ArrayList<>()).add(new GroupTaskCompletionContext.TestScore(
                                attempt.score(), attempt.createdAt()));
            }
        }

        Map<String, List<GroupTaskCompletionContext.TestScore>> questionSetTests = new HashMap<>();
        Set<Integer> questionSetIds = items.stream()
                .filter(item -> GroupTaskItem.TYPE_QUESTION_SET.equals(item.getItemType()))
                .map(GroupTaskItem::getRefId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (!questionSetIds.isEmpty() && !memberIds.isEmpty()) {
            for (AssessmentQuery.Attempt attempt : assessmentQuery.questionSetAttempts(
                    memberIds, questionSetIds, taskWindowStart)) {
                questionSetTests.computeIfAbsent(attempt.accountId() + "_" + attempt.questionSetId(),
                        key -> new ArrayList<>()).add(new GroupTaskCompletionContext.TestScore(
                                attempt.score(), attempt.createdAt()));
            }
        }

        return new GroupTaskCompletionContext(itemsByMessage, manual, chapterCounts, studies, accesses, visits,
                finishes, wordTests, questionSetTests);
    }
}
