package com.tick.group.internal.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tick.assessment.api.QuestionSetCatalog;
import com.tick.contracts.LearningActivityRecorded;
import com.tick.course.api.CourseCatalog;
import com.tick.group.internal.StudyGroupMemberQuery;
import com.tick.group.internal.event.GroupTaskPublishedEvent;
import com.tick.group.internal.persistence.GroupTaskItem;
import com.tick.group.internal.persistence.GroupTaskItemMapper;
import com.tick.group.internal.persistence.GroupTaskProgress;
import com.tick.group.internal.persistence.GroupTaskProgressMapper;
import com.tick.group.internal.persistence.StudyGroupMember;
import com.tick.group.internal.persistence.StudyGroupMessage;
import com.tick.group.internal.persistence.StudyGroupMessageMapper;
import com.tick.group.web.request.GroupTaskCreateVO;
import com.tick.group.web.request.GroupTaskItemCreateVO;
import com.tick.group.web.response.GroupMemberDetailVO;
import com.tick.group.web.response.GroupMessageVO;
import com.tick.group.web.response.GroupTaskItemVO;
import com.tick.group.web.response.GroupTaskProgressVO;
import com.tick.group.web.response.GroupTaskVO;
import com.tick.group.web.response.MemberTaskProgressVO;
import com.tick.identity.api.AccountDirectory;
import com.tick.identity.api.AccountDirectory.DisplayAccount;
import com.tick.monitor.Monitored;
import com.tick.notification.api.NotificationMessage;
import com.tick.notification.api.NotificationWriter;
import com.tick.resource.api.ResourceCatalog;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 小组学习任务服务实现。学习任务本体是 type = task 的消息，绑定项（课程/资源/组员访问/纯文本）
 * 存 db_group_task_item；完成判定：课程按章节覆盖度、资源按任务发布后的访问流水、
 * 组员访问按任务发布后的小组访问记录实时计算，纯文本由组员手动标记并落 db_group_task_progress。
 */
@Service
public class GroupTaskServiceImpl implements GroupTaskService {
    private static final int MAX_TITLE_LENGTH = 100;
    private static final int MAX_CONTENT_LENGTH = 2000;
    private static final int TASK_LIMIT = 100;
    private static final int MAX_TASK_ITEMS = 20;
    private static final int MAX_ITEM_TITLE_LENGTH = 200;
    private static final Set<String> ITEM_TYPES = Set.of(
            GroupTaskItem.TYPE_COURSE, GroupTaskItem.TYPE_RESOURCE,
            GroupTaskItem.TYPE_MEMBER_VISIT, GroupTaskItem.TYPE_TEXT,
            GroupTaskItem.TYPE_WORD_TEST, GroupTaskItem.TYPE_QUESTION_SET);

    private final StudyGroupMemberQuery memberQuery;
    private final StudyGroupMessageMapper messageMapper;
    private final GroupTaskItemMapper taskItemMapper;
    private final GroupTaskProgressMapper taskProgressMapper;
    private final CourseCatalog courseCatalog;
    private final ResourceCatalog resourceCatalog;
    private final QuestionSetCatalog questionSetCatalog;
    private final AccountDirectory accountDirectory;
    private final GroupTaskCompletionService completionService;
    private final ApplicationEventPublisher eventPublisher;
    private final NotificationWriter notificationWriter;

    public GroupTaskServiceImpl(StudyGroupMemberQuery memberQuery,
                                StudyGroupMessageMapper messageMapper,
                                GroupTaskItemMapper taskItemMapper,
                                GroupTaskProgressMapper taskProgressMapper,
                                CourseCatalog courseCatalog,
                                ResourceCatalog resourceCatalog,
                                QuestionSetCatalog questionSetCatalog,
                                AccountDirectory accountDirectory,
                                GroupTaskCompletionService completionService,
                                ApplicationEventPublisher eventPublisher,
                                NotificationWriter notificationWriter) {
        this.memberQuery = memberQuery;
        this.messageMapper = messageMapper;
        this.taskItemMapper = taskItemMapper;
        this.taskProgressMapper = taskProgressMapper;
        this.courseCatalog = courseCatalog;
        this.resourceCatalog = resourceCatalog;
        this.questionSetCatalog = questionSetCatalog;
        this.accountDirectory = accountDirectory;
        this.completionService = completionService;
        this.eventPublisher = eventPublisher;
        this.notificationWriter = notificationWriter;
    }

    @Override
    @Transactional
    public GroupMessageVO postTask(Integer accountId, Integer groupId, GroupTaskCreateVO vo) {
        StudyGroupMember self = memberQuery.membership(groupId, accountId);
        if (self == null) {
            return null;
        }
        if (!StudyGroupMember.ROLE_OWNER.equals(self.getRole())) {
            throw new SecurityException("只有组长可以发布学习任务");
        }
        String title = vo == null || vo.getTitle() == null ? "" : vo.getTitle().trim();
        if (title.isEmpty() || title.length() > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("任务标题不能为空且不超过 " + MAX_TITLE_LENGTH + " 字");
        }
        String content = normalizeContent(vo.getContent());
        LocalDateTime dueAt = vo.getDueAt();
        if (dueAt != null && dueAt.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("截止时间不能早于当前时间");
        }
        List<GroupTaskItem> items = normalizeItems(vo.getItems());
        StudyGroupMessage message = saveMessage(groupId, accountId, StudyGroupMessage.TYPE_TASK, title, content, dueAt);
        for (int i = 0; i < items.size(); i++) {
            GroupTaskItem item = items.get(i);
            item.setGroupId(groupId);
            item.setMessageId(message.getId());
            item.setSortOrder(i);
            taskItemMapper.insert(item);
        }
        notifyTaskPublished(groupId, accountId, title);
        eventPublisher.publishEvent(new GroupTaskPublishedEvent(groupId, message.getId()));
        DisplayAccount account = accountDirectory.findById(accountId);
        return toMessageVO(message, account, self.getRole());
    }

    @Override
    public List<GroupTaskVO> listTasks(Integer accountId, Integer groupId) {
        List<StudyGroupMember> members = memberQuery.membersOf(groupId);
        if (members.stream().noneMatch(member -> member.getAccountId().equals(accountId))) {
            return null;
        }
        List<StudyGroupMessage> tasks = taskMessages(groupId);
        if (tasks.isEmpty()) {
            return List.of();
        }
        GroupTaskCompletionContext ctx = completionService.loadContext(groupId, tasks, members);
        Map<Integer, String> names = memberQuery.usernames(tasks.stream().map(StudyGroupMessage::getAccountId).toList());
        return tasks.stream()
                .map(task -> toTaskVO(task, accountId, members, ctx, names.get(task.getAccountId())))
                .toList();
    }

    @Override
    @Transactional
    @Monitored(slowThresholdMillis = 800)
    public GroupTaskVO completeTaskItem(Integer accountId, Integer groupId, Integer taskId, Integer itemId) {
        StudyGroupMember self = memberQuery.membership(groupId, accountId);
        if (self == null) {
            return null;
        }
        GroupTaskItem item = taskItemMapper.selectById(itemId);
        StudyGroupMessage task = item == null ? null : messageMapper.selectById(taskId);
        if (item == null || task == null
                || !groupId.equals(item.getGroupId()) || !groupId.equals(task.getGroupId())
                || !taskId.equals(item.getMessageId())
                || !StudyGroupMessage.TYPE_TASK.equals(task.getType())) {
            return null;
        }
        if (!GroupTaskItem.TYPE_TEXT.equals(item.getItemType())) {
            throw new IllegalArgumentException("该任务项由系统自动判定完成，无需手动标记");
        }
        Long exists = taskProgressMapper.selectCount(new LambdaQueryWrapper<GroupTaskProgress>()
                .eq(GroupTaskProgress::getItemId, itemId)
                .eq(GroupTaskProgress::getAccountId, accountId));
        if (exists == null || exists == 0) {
            GroupTaskProgress progress = new GroupTaskProgress();
            progress.setItemId(itemId);
            progress.setAccountId(accountId);
            progress.setCompletedAt(LocalDateTime.now());
            try {
                taskProgressMapper.insert(progress);
            } catch (DuplicateKeyException ignored) {
                // 并发重复标记，唯一键兜底，幂等处理
            }
        }
        eventPublisher.publishEvent(new LearningActivityRecorded(accountId));
        List<StudyGroupMember> members = memberQuery.membersOf(groupId);
        GroupTaskCompletionContext ctx = completionService.loadContext(groupId, List.of(task), members);
        DisplayAccount publisher = accountDirectory.findById(task.getAccountId());
        return toTaskVO(task, accountId, members, ctx,
                publisher == null ? null : publisher.username());
    }

    @Override
    public GroupTaskProgressVO taskProgress(Integer accountId, Integer groupId, Integer taskId) {
        StudyGroupMember self = memberQuery.membership(groupId, accountId);
        if (self == null) {
            return null;
        }
        if (!StudyGroupMember.ROLE_OWNER.equals(self.getRole())) {
            throw new SecurityException("只有组长可以查看任务完成进度");
        }
        StudyGroupMessage task = messageMapper.selectById(taskId);
        if (task == null || !groupId.equals(task.getGroupId())
                || !StudyGroupMessage.TYPE_TASK.equals(task.getType())) {
            return null;
        }
        List<StudyGroupMember> members = memberQuery.membersOf(groupId);
        List<StudyGroupMember> eligibleMembers = eligibleMembers(members, task.getCreatedAt());
        GroupTaskCompletionContext ctx = completionService.loadContext(groupId, List.of(task), members);
        List<GroupTaskItem> items = ctx.items(taskId);

        List<GroupTaskItemVO> itemVOs = new ArrayList<>();
        for (GroupTaskItem item : items) {
            int completedCount = 0;
            for (StudyGroupMember member : eligibleMembers) {
                if (itemState(ctx, item, member.getAccountId(), task.getCreatedAt(), member.getJoinedAt()).completed()) {
                    completedCount++;
                }
            }
            itemVOs.add(new GroupTaskItemVO(item.getId(), item.getItemType(), item.getRefId(),
                    item.getSource(), item.getPassScore(), item.getTitle(), null, null, completedCount));
        }
        Map<Integer, String> names = memberQuery.usernames(members.stream().map(StudyGroupMember::getAccountId).toList());
        List<MemberTaskProgressVO> memberVOs = members.stream()
                .map(member -> memberProgress(ctx, task, items, member, names.get(member.getAccountId())))
                .toList();
        return new GroupTaskProgressVO(taskId, task.getTitle(), itemVOs, memberVOs);
    }

    @Override
    public GroupMemberDetailVO memberDetail(Integer accountId, Integer groupId, Integer memberAccountId) {
        if (memberQuery.membership(groupId, accountId) == null) {
            return null;
        }
        StudyGroupMember target = memberQuery.membership(groupId, memberAccountId);
        if (target == null) {
            return null;
        }
        AccountDirectory.MemberProfile account = accountDirectory.memberProfile(memberAccountId);
        List<StudyGroupMessage> tasks = taskMessages(groupId);
        List<StudyGroupMember> members = memberQuery.membersOf(groupId);
        GroupTaskCompletionContext ctx = tasks.isEmpty()
                ? GroupTaskCompletionContext.empty()
                : completionService.loadContext(groupId, tasks, members);
        List<GroupMemberDetailVO.TaskStatus> taskStatuses = tasks.stream()
                .map(task -> {
                    List<GroupTaskItem> items = ctx.items(task.getId());
                    List<GroupTaskItemVO> itemVOs = items.stream()
                            .map(item -> {
                                GroupTaskItemState state = itemState(ctx, item, memberAccountId,
                                        task.getCreatedAt(), target.getJoinedAt());
                                return new GroupTaskItemVO(item.getId(), item.getItemType(), item.getRefId(),
                                        item.getSource(), item.getPassScore(), item.getTitle(),
                                        state.completed(), state.completedAt(), null);
                            })
                            .toList();
                    long done = itemVOs.stream().filter(vo -> Boolean.TRUE.equals(vo.getMyCompleted())).count();
                    boolean eligible = target.getJoinedAt() == null || task.getCreatedAt() == null
                            || !target.getJoinedAt().isAfter(task.getCreatedAt());
                    Integer percent = !eligible || items.isEmpty() ? null
                            : (int) Math.round(done * 100.0 / items.size());
                    return new GroupMemberDetailVO.TaskStatus(task.getId(), task.getTitle(),
                            task.getCreatedAt(), (int) done, items.size(), percent, itemVOs);
                })
                .toList();
        return new GroupMemberDetailVO(memberAccountId,
                account == null ? null : account.username(),
                account == null ? null : account.email(),
                account == null ? null : account.bio(),
                target.getRole(), target.getJoinedAt(), taskStatuses, account == null ? null : account.avatar());
    }

    private void notifyTaskPublished(Integer groupId, Integer publisherId, String title) {
        for (StudyGroupMember member : memberQuery.membersOf(groupId)) {
            if (publisherId.equals(member.getAccountId())) {
                continue;
            }
            notificationWriter.send(member.getAccountId(), new NotificationMessage("小组发布了新学习任务",
                    title, "/groups/" + groupId, "group_task_published"));
        }
    }

    private static String itemType(GroupTaskItemCreateVO item) {
        return item == null || item.getType() == null ? "" : item.getType().trim();
    }

    private static Set<Integer> referenceIds(List<GroupTaskItemCreateVO> items, String type) {
        Set<Integer> ids = new LinkedHashSet<>();
        for (GroupTaskItemCreateVO item : items) {
            if (type.equals(itemType(item)) && item.getRefId() != null) {
                ids.add(item.getRefId());
            }
        }
        return ids;
    }

    /**
     * 发布任务时校验并构建绑定项：course/resource/question_set 取关联实体标题，
     * word_test 使用词表来源，member_visit/text 使用自定义标题。
     */
    private List<GroupTaskItem> normalizeItems(List<GroupTaskItemCreateVO> vos) {
        if (vos == null || vos.isEmpty()) {
            return List.of();
        }
        if (vos.size() > MAX_TASK_ITEMS) {
            throw new IllegalArgumentException("任务绑定项最多 " + MAX_TASK_ITEMS + " 个");
        }
        // 仅查询时去重，按原始顺序逐项校验并保留同一题集的不同及格分。
        var courses = courseCatalog.findByIds(referenceIds(vos, GroupTaskItem.TYPE_COURSE));
        var resources = resourceCatalog.findByIds(referenceIds(vos, GroupTaskItem.TYPE_RESOURCE));
        var setTitles = questionSetCatalog.titlesByIds(referenceIds(vos, GroupTaskItem.TYPE_QUESTION_SET));
        List<GroupTaskItem> items = new ArrayList<>();
        for (GroupTaskItemCreateVO itemVO : vos) {
            String type = itemType(itemVO);
            if (!ITEM_TYPES.contains(type)) {
                throw new IllegalArgumentException("不支持的任务项类型");
            }
            GroupTaskItem item = new GroupTaskItem();
            item.setItemType(type);
            switch (type) {
                case GroupTaskItem.TYPE_COURSE -> {
                    CourseCatalog.Summary course = itemVO.getRefId() == null ? null
                            : courses.get(itemVO.getRefId());
                    if (course == null) {
                        throw new IllegalArgumentException("绑定的课程不存在");
                    }
                    item.setRefId(course.id());
                    item.setTitle(course.title());
                }
                case GroupTaskItem.TYPE_RESOURCE -> {
                    ResourceCatalog.Summary resource = itemVO.getRefId() == null ? null
                            : resources.get(itemVO.getRefId());
                    if (resource == null) {
                        throw new IllegalArgumentException("绑定的资源不存在");
                    }
                    item.setRefId(resource.id());
                    item.setTitle(resource.title());
                }
                case GroupTaskItem.TYPE_WORD_TEST -> {
                    String source = itemVO.getSource() == null ? "" : itemVO.getSource().trim().toLowerCase();
                    if (!"cet4".equals(source) && !"cet6".equals(source)) {
                        throw new IllegalArgumentException("单词测试必须选择 CET-4 或 CET-6 词表");
                    }
                    item.setSource(source);
                    item.setPassScore(validatePassScore(itemVO.getPassScore()));
                    String title = itemVO.getTitle() == null ? "" : itemVO.getTitle().trim();
                    item.setTitle(title.isEmpty()
                            ? ("cet4".equals(source) ? "CET-4" : "CET-6") + " 单词测试（≥" + item.getPassScore() + "分）"
                            : title);
                }
                case GroupTaskItem.TYPE_QUESTION_SET -> {
                    String setTitle = itemVO.getRefId() == null ? null : setTitles.get(itemVO.getRefId());
                    if (setTitle == null) {
                        throw new IllegalArgumentException("绑定的题集不存在");
                    }
                    item.setRefId(itemVO.getRefId());
                    item.setPassScore(validatePassScore(itemVO.getPassScore()));
                    String title = itemVO.getTitle() == null ? "" : itemVO.getTitle().trim();
                    item.setTitle(title.isEmpty()
                            ? setTitle + "（≥" + item.getPassScore() + "分）" : title);
                }
                default -> {
                    String title = itemVO.getTitle() == null ? "" : itemVO.getTitle().trim();
                    if (title.isEmpty() || title.length() > MAX_ITEM_TITLE_LENGTH) {
                        throw new IllegalArgumentException(
                                "任务项标题不能为空且不超过 " + MAX_ITEM_TITLE_LENGTH + " 字");
                    }
                    item.setTitle(title);
                }
            }
            items.add(item);
        }
        return items;
    }

    private MemberTaskProgressVO memberProgress(GroupTaskCompletionContext ctx, StudyGroupMessage task,
                                                List<GroupTaskItem> items, StudyGroupMember member,
                                                String username) {
        List<MemberTaskProgressVO.ItemStatus> statuses = items.stream()
                .map(item -> {
                    GroupTaskItemState state = itemState(ctx, item, member.getAccountId(),
                            task.getCreatedAt(), member.getJoinedAt());
                    return new MemberTaskProgressVO.ItemStatus(item.getId(), state.completed(),
                            state.completedAt());
                })
                .toList();
        long done = statuses.stream().filter(MemberTaskProgressVO.ItemStatus::getCompleted).count();
        boolean eligible = member.getJoinedAt() == null || task.getCreatedAt() == null
                || !member.getJoinedAt().isAfter(task.getCreatedAt());
        Integer percent = !eligible || items.isEmpty() ? null
                : (int) Math.round(done * 100.0 / items.size());
        return new MemberTaskProgressVO(member.getAccountId(), username, member.getRole(),
                (int) done, items.size(), percent, statuses);
    }

    private GroupTaskVO toTaskVO(StudyGroupMessage task, Integer viewerId,
                                 List<StudyGroupMember> members, GroupTaskCompletionContext ctx, String username) {
        List<GroupTaskItem> items = ctx.items(task.getId());
        List<StudyGroupMember> eligibleMembers = eligibleMembers(members, task.getCreatedAt());
        StudyGroupMember viewer = members.stream()
                .filter(member -> member.getAccountId().equals(viewerId))
                .findFirst().orElse(null);
        List<GroupTaskItemVO> itemVOs = new ArrayList<>();
        int myCompleted = 0;
        int totalCompletions = 0;
        for (GroupTaskItem item : items) {
            GroupTaskItemState mine = itemState(ctx, item, viewerId, task.getCreatedAt(),
                    viewer == null ? null : viewer.getJoinedAt());
            if (mine.completed()) {
                myCompleted++;
            }
            int completedCount = 0;
            for (StudyGroupMember member : eligibleMembers) {
                if (itemState(ctx, item, member.getAccountId(), task.getCreatedAt(), member.getJoinedAt()).completed()) {
                    completedCount++;
                }
            }
            totalCompletions += completedCount;
            itemVOs.add(new GroupTaskItemVO(item.getId(), item.getItemType(), item.getRefId(),
                    item.getSource(), item.getPassScore(), item.getTitle(),
                    mine.completed(), mine.completedAt(), completedCount));
        }
        Integer percent = items.isEmpty() || eligibleMembers.isEmpty() ? null
                : (int) Math.round(totalCompletions * 100.0 / (items.size() * (double) eligibleMembers.size()));
        LocalDateTime finishedAt = ctx.finishAt(task.getId(), viewerId);
        boolean myFinished = finishedAt != null;
        boolean lateCompleted = myFinished && task.getDueAt() != null && finishedAt.isAfter(task.getDueAt());
        return new GroupTaskVO(task.getId(), task.getTitle(), task.getContent(), task.getAccountId(),
                username, task.getCreatedAt(), task.getDueAt(), myFinished, finishedAt, lateCompleted,
                itemVOs, members.size(), myCompleted, items.size(), totalCompletions, percent);
    }

    private List<StudyGroupMember> eligibleMembers(List<StudyGroupMember> members, LocalDateTime taskCreatedAt) {
        if (taskCreatedAt == null) {
            return members;
        }
        return members.stream()
                .filter(member -> member.getJoinedAt() == null || !member.getJoinedAt().isAfter(taskCreatedAt))
                .toList();
    }

    private GroupTaskItemState itemState(GroupTaskCompletionContext ctx, GroupTaskItem item,
                                         Integer accountId, LocalDateTime taskCreatedAt,
                                         LocalDateTime memberJoinedAt) {
        return completionService.state(ctx, item, accountId, taskCreatedAt, memberJoinedAt);
    }

    private List<StudyGroupMessage> taskMessages(Integer groupId) {
        return messageMapper.selectList(
                new LambdaQueryWrapper<StudyGroupMessage>()
                        .eq(StudyGroupMessage::getGroupId, groupId)
                        .eq(StudyGroupMessage::getType, StudyGroupMessage.TYPE_TASK)
                        .orderByAsc(StudyGroupMessage::getId)
                        .last("LIMIT " + TASK_LIMIT));
    }

    private StudyGroupMessage saveMessage(Integer groupId, Integer accountId, String type,
                                          String title, String content, LocalDateTime dueAt) {
        StudyGroupMessage message = new StudyGroupMessage();
        message.setGroupId(groupId);
        message.setAccountId(accountId);
        message.setType(type);
        message.setTitle(title);
        message.setContent(content);
        message.setDueAt(dueAt);
        message.setCreatedAt(LocalDateTime.now());
        messageMapper.insert(message);
        return message;
    }

    private int validatePassScore(Integer passScore) {
        if (passScore == null || passScore < 0 || passScore > 100) {
            throw new IllegalArgumentException("测试任务项及格分必须在 0 到 100 之间");
        }
        return passScore;
    }

    private String normalizeContent(String content) {
        String trimmed = content == null ? "" : content.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException("内容不能为空且不超过 " + MAX_CONTENT_LENGTH + " 字");
        }
        return trimmed;
    }

    private GroupMessageVO toMessageVO(StudyGroupMessage message, DisplayAccount account, String role) {
        return new GroupMessageVO(
                message.getId(),
                message.getAccountId(),
                account == null ? null : account.username(),
                role,
                message.getType(),
                message.getTitle(),
                message.getContent(),
                message.getCreatedAt(),
                account == null ? null : account.avatar());
    }
}
