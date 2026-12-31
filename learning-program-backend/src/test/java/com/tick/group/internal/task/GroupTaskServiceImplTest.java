package com.tick.group.internal.task;

import com.tick.assessment.api.QuestionSetCatalog;
import com.tick.course.api.CourseCatalog;
import com.tick.group.internal.StudyGroupMemberQuery;
import com.tick.group.internal.persistence.GroupTaskItem;
import com.tick.group.internal.persistence.GroupTaskItemMapper;
import com.tick.group.internal.persistence.GroupTaskProgress;
import com.tick.group.internal.persistence.GroupTaskProgressMapper;
import com.tick.group.internal.persistence.StudyGroupMember;
import com.tick.group.internal.persistence.StudyGroupMessage;
import com.tick.group.internal.persistence.StudyGroupMessageMapper;
import com.tick.group.web.request.GroupTaskCreateVO;
import com.tick.group.web.request.GroupTaskItemCreateVO;
import com.tick.group.web.response.GroupMessageVO;
import com.tick.identity.api.AccountDirectory;
import com.tick.identity.api.AccountDirectory.DisplayAccount;
import com.tick.notification.api.NotificationWriter;
import com.tick.resource.api.ResourceCatalog;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class GroupTaskServiceImplTest {
    private final StudyGroupMemberQuery memberQuery = mock(StudyGroupMemberQuery.class);
    private final StudyGroupMessageMapper messageMapper = mock(StudyGroupMessageMapper.class);
    private final GroupTaskItemMapper taskItemMapper = mock(GroupTaskItemMapper.class);
    private final GroupTaskProgressMapper taskProgressMapper = mock(GroupTaskProgressMapper.class);
    private final CourseCatalog courseCatalog = mock(CourseCatalog.class);
    private final ResourceCatalog resourceCatalog = mock(ResourceCatalog.class);
    private final AccountDirectory accountDirectory = mock(AccountDirectory.class);
    private final QuestionSetCatalog questionSetCatalog = mock(QuestionSetCatalog.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final NotificationWriter notificationWriter = mock(NotificationWriter.class);
    private final GroupTaskCompletionService completionService = mock(GroupTaskCompletionService.class);

    private GroupTaskServiceImpl service() {
        return new GroupTaskServiceImpl(memberQuery, messageMapper, taskItemMapper, taskProgressMapper,
                courseCatalog, resourceCatalog, questionSetCatalog, accountDirectory, completionService,
                eventPublisher, notificationWriter);
    }

    private StudyGroupMember member(int accountId, String role) {
        StudyGroupMember member = new StudyGroupMember();
        member.setId(accountId + 100);
        member.setGroupId(10);
        member.setAccountId(accountId);
        member.setRole(role);
        return member;
    }

    @Test
    void nonMemberCannotPublishOrReadTasks() {
        when(memberQuery.membership(10, 1)).thenReturn(null);
        when(memberQuery.membersOf(10)).thenReturn(List.of());

        assertNull(service().postTask(1, 10, new GroupTaskCreateVO()));
        assertNull(service().listTasks(1, 10));
        assertNull(service().taskProgress(1, 10, 5));
        assertNull(service().memberDetail(1, 10, 2));
        verifyNoInteractions(accountDirectory);
    }

    @Test
    void onlyOwnerCanPublishTaskAndViewProgress() {
        when(memberQuery.membership(10, 1)).thenReturn(member(1, StudyGroupMember.ROLE_MEMBER));

        assertThrows(SecurityException.class,
                () -> service().postTask(1, 10, new GroupTaskCreateVO()));
        assertThrows(SecurityException.class,
                () -> service().taskProgress(1, 10, 5));
    }

    @Test
    void ownerCanPublishTaskWithItems() {
        when(memberQuery.membership(10, 1)).thenReturn(member(1, StudyGroupMember.ROLE_OWNER));
        when(messageMapper.insert(any(StudyGroupMessage.class))).thenAnswer(invocation -> {
            StudyGroupMessage message = invocation.getArgument(0);
            message.setId(5);
            return 1;
        });
        DisplayAccount owner = new DisplayAccount(1, "组长", null);
        when(accountDirectory.findById(1)).thenReturn(owner);

        GroupTaskItemCreateVO item = new GroupTaskItemCreateVO();
        item.setType(GroupTaskItem.TYPE_TEXT);
        item.setTitle("阅读一章");
        GroupTaskCreateVO vo = new GroupTaskCreateVO();
        vo.setTitle("本周学习任务");
        vo.setContent("请完成阅读并标记");
        vo.setItems(List.of(item));

        GroupMessageVO result = service().postTask(1, 10, vo);

        assertNotNull(result);
        assertEquals("本周学习任务", result.getTitle());
        verify(taskItemMapper).insert(any(GroupTaskItem.class));
    }

    @Test
    void publishBatchesLookupsAndKeepsOriginalItemOrder() {
        when(memberQuery.membership(10, 1)).thenReturn(member(1, StudyGroupMember.ROLE_OWNER));
        when(questionSetCatalog.titlesByIds(Set.of(2, 3))).thenReturn(Map.of(2, "基础", 3, "进阶"));
        when(courseCatalog.findByIds(Set.of(2))).thenReturn(Map.of(2, new CourseCatalog.Summary(2, "课程")));
        when(resourceCatalog.findByIds(Set.of(2))).thenReturn(Map.of(2, new ResourceCatalog.Summary(2, "资料")));
        GroupTaskCreateVO vo = new GroupTaskCreateVO();
        vo.setTitle("复习");
        vo.setContent("本周任务");
        vo.setItems(List.of(binding(" question_set ", 2, 60), binding("course", 2, null),
                binding("question_set", 3, 70), binding("resource", 2, null), binding("question_set", 2, 90)));

        service().postTask(1, 10, vo);

        verify(questionSetCatalog).titlesByIds(Set.of(2, 3));
        verify(courseCatalog).findByIds(Set.of(2));
        verify(resourceCatalog).findByIds(Set.of(2));
        verifyNoMoreInteractions(questionSetCatalog, courseCatalog, resourceCatalog);
        ArgumentCaptor<GroupTaskItem> saved = ArgumentCaptor.forClass(GroupTaskItem.class);
        verify(taskItemMapper, times(5)).insert(saved.capture());
        assertEquals(List.of("基础（≥60分）", "课程", "进阶（≥70分）", "资料", "基础（≥90分）"),
                saved.getAllValues().stream().map(GroupTaskItem::getTitle).toList());
    }

    private GroupTaskItemCreateVO binding(String type, int id, Integer passScore) {
        GroupTaskItemCreateVO item = new GroupTaskItemCreateVO();
        item.setType(type);
        item.setRefId(id);
        item.setPassScore(passScore);
        return item;
    }

    @Test
    void autoJudgedItemCannotBeCompletedManually() {
        when(memberQuery.membership(10, 1)).thenReturn(member(1, StudyGroupMember.ROLE_MEMBER));
        GroupTaskItem item = new GroupTaskItem();
        item.setId(3);
        item.setGroupId(10);
        item.setMessageId(5);
        item.setItemType(GroupTaskItem.TYPE_COURSE);
        when(taskItemMapper.selectById(3)).thenReturn(item);
        when(messageMapper.selectById(5)).thenReturn(taskMessage(5));

        assertThrows(IllegalArgumentException.class,
                () -> service().completeTaskItem(1, 10, 5, 3));
        verify(taskProgressMapper, never()).insert(any(GroupTaskProgress.class));
    }

    @Test
    void itemFromAnotherGroupTaskIsRejected() {
        when(memberQuery.membership(10, 1)).thenReturn(member(1, StudyGroupMember.ROLE_MEMBER));
        GroupTaskItem item = new GroupTaskItem();
        item.setId(3);
        item.setGroupId(10);
        item.setMessageId(5);
        item.setItemType(GroupTaskItem.TYPE_TEXT);
        when(taskItemMapper.selectById(3)).thenReturn(item);
        StudyGroupMessage task = taskMessage(5);
        task.setGroupId(20);
        when(messageMapper.selectById(5)).thenReturn(task);

        assertNull(service().completeTaskItem(1, 10, 5, 3));
        verify(taskProgressMapper, never()).selectCount(any());
        verify(taskProgressMapper, never()).insert(any(GroupTaskProgress.class));
    }

    @Test
    void repeatedTextCompletionDoesNotInsertAgain() {
        when(memberQuery.membership(10, 1)).thenReturn(member(1, StudyGroupMember.ROLE_MEMBER));
        StudyGroupMember member = member(1, StudyGroupMember.ROLE_MEMBER);
        GroupTaskItem item = new GroupTaskItem();
        item.setId(3);
        item.setGroupId(10);
        item.setMessageId(5);
        item.setItemType(GroupTaskItem.TYPE_TEXT);
        when(taskItemMapper.selectById(3)).thenReturn(item);
        StudyGroupMessage task = taskMessage(5);
        when(messageMapper.selectById(5)).thenReturn(task);
        when(taskProgressMapper.selectCount(any())).thenReturn(1L);
        when(memberQuery.membersOf(10)).thenReturn(List.of(member));
        when(completionService.loadContext(10, List.of(task), List.of(member)))
                .thenReturn(com.tick.group.internal.task.GroupTaskCompletionContext.empty());

        service().completeTaskItem(1, 10, 5, 3);

        verify(taskProgressMapper, never()).insert(any(GroupTaskProgress.class));
    }

    private StudyGroupMessage taskMessage(int id) {
        StudyGroupMessage message = new StudyGroupMessage();
        message.setId(id);
        message.setGroupId(10);
        message.setAccountId(1);
        message.setType(StudyGroupMessage.TYPE_TASK);
        message.setTitle("任务");
        return message;
    }
}
