package com.tick.group.internal.task;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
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
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GroupTaskCompletionServiceTest {
    private static final LocalDateTime PUBLISHED_AT = LocalDateTime.of(2026, 12, 1, 9, 0);

    private final GroupTaskItemMapper taskItemMapper = mock(GroupTaskItemMapper.class);
    private final GroupTaskProgressMapper taskProgressMapper = mock(GroupTaskProgressMapper.class);
    private final GroupTaskFinishMapper taskFinishMapper = mock(GroupTaskFinishMapper.class);
    private final GroupMemberVisitMapper visitMapper = mock(GroupMemberVisitMapper.class);
    private final CourseProgressQuery courseProgressQuery = mock(CourseProgressQuery.class);
    private final ResourceAccessQuery resourceAccessQuery = mock(ResourceAccessQuery.class);
    private final AssessmentQuery assessmentQuery = mock(AssessmentQuery.class);

    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, GroupTaskItem.class);
        TableInfoHelper.initTableInfo(assistant, GroupTaskProgress.class);
        TableInfoHelper.initTableInfo(assistant, GroupTaskFinish.class);
        TableInfoHelper.initTableInfo(assistant, GroupMemberVisit.class);
    }

    private GroupTaskCompletionService service() {
        return new GroupTaskCompletionService(taskItemMapper, taskProgressMapper, taskFinishMapper, visitMapper,
                courseProgressQuery, resourceAccessQuery, assessmentQuery,
                List.of(new CourseGroupTaskItemJudge(), new ResourceGroupTaskItemJudge()));
    }

    @Test
    void earlierStudyCountsForMembersJoiningByPublicationTime() {
        var study = new GroupTaskCompletionContext.CourseStudy(2, PUBLISHED_AT.minusDays(1));
        var context = new GroupTaskCompletionContext(Map.of(), Map.of(), Map.of(7, 2L),
                Map.of("2_7", study), Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
        var course = item(1, GroupTaskItem.TYPE_COURSE, 7);
        var service = service();
        assertTrue(service.state(context, course, 2, PUBLISHED_AT, PUBLISHED_AT).completed());
        assertFalse(service.state(context, course, 2, PUBLISHED_AT, PUBLISHED_AT.plusSeconds(1)).completed());
    }

    @Test
    void loadsCourseAndResourceFactsThroughPublicQueriesAndSkipsUnusedSources() {
        StudyGroupMessage task = new StudyGroupMessage();
        task.setId(5);
        task.setGroupId(10);
        task.setCreatedAt(PUBLISHED_AT);
        StudyGroupMember member = new StudyGroupMember();
        member.setId(1);
        member.setGroupId(10);
        member.setAccountId(2);

        GroupTaskItem course = item(1, GroupTaskItem.TYPE_COURSE, 7);
        GroupTaskItem resource = item(2, GroupTaskItem.TYPE_RESOURCE, 9);
        when(taskItemMapper.selectList(any())).thenReturn(List.of(course, resource));
        when(taskProgressMapper.selectList(any())).thenReturn(List.of());
        when(taskFinishMapper.selectList(any())).thenReturn(List.of());
        when(visitMapper.selectList(any())).thenReturn(List.of());
        when(courseProgressQuery.coverage(List.of(2), Set.of(7))).thenReturn(List.of(
                new CourseProgressQuery.Coverage(2, 7, 2, 2, PUBLISHED_AT.plusMinutes(10))));
        when(resourceAccessQuery.latest(List.of(2), Set.of(9), PUBLISHED_AT)).thenReturn(List.of(
                new ResourceAccessQuery.Access(2, 9, PUBLISHED_AT.plusMinutes(20))));

        GroupTaskCompletionService service = service();
        GroupTaskCompletionContext context = service.loadContext(10, List.of(task), List.of(member));

        assertEquals(2, context.chapterCount(7));
        assertEquals(2, context.courseStudy(2, 7).count());
        assertEquals(PUBLISHED_AT.plusMinutes(10), context.courseStudy(2, 7).lastAt());
        assertEquals(PUBLISHED_AT.plusMinutes(20), context.resourceAccessAt(2, 9));
        assertTrue(service.state(context, course, 2, PUBLISHED_AT, null).completed());
        assertTrue(service.state(context, resource, 2, PUBLISHED_AT, null).completed());
        verifyNoInteractions(assessmentQuery);
    }

    private static GroupTaskItem item(int id, String type, int refId) {
        GroupTaskItem item = new GroupTaskItem();
        item.setId(id);
        item.setMessageId(5);
        item.setItemType(type);
        item.setRefId(refId);
        return item;
    }
}
