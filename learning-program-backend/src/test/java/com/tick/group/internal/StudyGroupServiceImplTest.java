package com.tick.group.internal;

import com.tick.exception.NotFoundException;
import com.tick.group.internal.persistence.GroupMemberVisitMapper;
import com.tick.group.internal.persistence.StudyGroup;
import com.tick.group.internal.persistence.StudyGroupJoinRequest;
import com.tick.group.internal.persistence.StudyGroupJoinRequestMapper;
import com.tick.group.internal.persistence.StudyGroupMapper;
import com.tick.group.internal.persistence.StudyGroupMember;
import com.tick.group.internal.persistence.StudyGroupMemberMapper;
import com.tick.group.internal.persistence.StudyGroupMessageMapper;
import com.tick.group.web.request.StudyGroupJoinVO;
import com.tick.group.web.request.StudyGroupSettingsUpdateVO;
import com.tick.group.web.response.GroupJoinResultVO;
import com.tick.identity.api.AccountDirectory;
import com.tick.notification.api.NotificationWriter;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.SecureRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 移除组员必须区分「小组/成员不存在」与「没有权限」，否则前端会把 404 场景当成越权。
 */
class StudyGroupServiceImplTest {
    private final StudyGroupMemberMapper memberMapper = mock(StudyGroupMemberMapper.class);
    private final StudyGroupJoinRequestMapper joinRequestMapper = mock(StudyGroupJoinRequestMapper.class);

    private StudyGroupServiceImpl service() {
        return service(new StudyGroupMemberQuery(
                memberMapper, mock(AccountDirectory.class)));
    }

    private StudyGroupServiceImpl service(StudyGroupMemberQuery memberQuery) {
        return new StudyGroupServiceImpl(
                memberMapper,
                mock(StudyGroupMessageMapper.class),
                mock(GroupMemberVisitMapper.class),
                joinRequestMapper,
                memberQuery,
                mock(NotificationWriter.class),
                mock(ApplicationEventPublisher.class));
    }

    private StudyGroupMember member(int id, int accountId, String role) {
        StudyGroupMember member = new StudyGroupMember();
        member.setId(id);
        member.setGroupId(10);
        member.setAccountId(accountId);
        member.setRole(role);
        return member;
    }

    @Test
    void nonMemberGetsNotFoundInsteadOfForbidden() {
        when(memberMapper.selectOne(any())).thenReturn(null);

        NotFoundException exception = assertThrows(NotFoundException.class,
                () -> service().removeMember(1, 10, 2));

        assertEquals("小组不存在或你不是小组成员", exception.getMessage());
    }

    @Test
    void memberWithoutOwnerRoleGetsForbidden() {
        when(memberMapper.selectOne(any()))
                .thenReturn(member(11, 1, StudyGroupMember.ROLE_MEMBER));

        SecurityException exception = assertThrows(SecurityException.class,
                () -> service().removeMember(1, 10, 2));

        assertEquals("只有组长可以移除组员", exception.getMessage());
    }

    @Test
    void ownerCannotRemoveSelf() {
        when(memberMapper.selectOne(any()))
                .thenReturn(member(11, 1, StudyGroupMember.ROLE_OWNER));

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> service().removeMember(1, 10, 1));

        assertEquals("不能移除自己", exception.getMessage());
    }

    @Test
    void missingTargetGetsNotFound() {
        when(memberMapper.selectOne(any()))
                .thenReturn(member(11, 1, StudyGroupMember.ROLE_OWNER))
                .thenReturn(null);

        assertThrows(NotFoundException.class, () -> service().removeMember(1, 10, 2));
    }

    @Test
    void inviteCodeUsesTheFullAlphabetRange() {
        SecureRandom random = mock(SecureRandom.class);
        when(random.nextInt(32)).thenReturn(31);
        StudyGroupServiceImpl service = service();
        ReflectionTestUtils.setField(service, "random", random);
        ReflectionTestUtils.setField(service, "baseMapper", mock(StudyGroupMapper.class));

        String code = ReflectionTestUtils.invokeMethod(service, "generateInviteCode");

        assertEquals("99999999", code);
        verify(random, times(8)).nextInt(32);
    }

    @Test
    void concurrentJoinConflictReturnsFriendlyMessage() {
        StudyGroupMapper groupMapper = mock(StudyGroupMapper.class);
        StudyGroupMemberQuery memberQuery = mock(StudyGroupMemberQuery.class);
        StudyGroupServiceImpl service = service(memberQuery);
        ReflectionTestUtils.setField(service, "baseMapper", groupMapper);

        StudyGroup group = new StudyGroup();
        group.setId(10);
        group.setName("重构测试小组");
        group.setOwnerId(7);
        group.setInviteCode("ABCDEFGH");
        when(groupMapper.selectOne(any())).thenReturn(group);
        when(memberQuery.membership(10, 1)).thenReturn(null);
        when(memberMapper.insert(any(StudyGroupMember.class)))
                .thenThrow(new DuplicateKeyException("duplicate"));
        StudyGroupJoinVO vo = new StudyGroupJoinVO();
        vo.setInviteCode("abcdefgh");

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> service.joinByCode(1, vo));

        assertEquals("你已经在该小组中", exception.getMessage());
        verify(memberMapper).insert(any(StudyGroupMember.class));
    }

    @Test
    void ownerCanRemoveGroupMember() {
        StudyGroupMember target = member(12, 2, StudyGroupMember.ROLE_MEMBER);
        when(memberMapper.selectOne(any()))
                .thenReturn(member(11, 1, StudyGroupMember.ROLE_OWNER))
                .thenReturn(target);

        service().removeMember(1, 10, 2);

        verify(memberMapper).deleteById(12);
    }

    @Test
    void joinWithApprovalCreatesPendingRequestInsteadOfMember() {
        StudyGroupMapper groupMapper = mock(StudyGroupMapper.class);
        StudyGroupMemberQuery memberQuery = mock(StudyGroupMemberQuery.class);
        StudyGroupServiceImpl service = service(memberQuery);
        ReflectionTestUtils.setField(service, "baseMapper", groupMapper);

        when(groupMapper.selectOne(any())).thenReturn(group(true));
        when(memberQuery.membership(10, 1)).thenReturn(null);

        GroupJoinResultVO result = service.joinByCode(1, inviteCodeVO());

        assertEquals(GroupJoinResultVO.STATUS_PENDING, result.getStatus());
        verify(joinRequestMapper).insert(any(StudyGroupJoinRequest.class));
        verify(memberMapper, never()).insert(any(StudyGroupMember.class));
    }

    @Test
    void duplicatePendingRequestIsRejected() {
        StudyGroupMapper groupMapper = mock(StudyGroupMapper.class);
        StudyGroupMemberQuery memberQuery = mock(StudyGroupMemberQuery.class);
        StudyGroupServiceImpl service = service(memberQuery);
        ReflectionTestUtils.setField(service, "baseMapper", groupMapper);

        when(groupMapper.selectOne(any())).thenReturn(group(true));
        when(memberQuery.membership(10, 1)).thenReturn(null);
        when(joinRequestMapper.selectOne(any())).thenReturn(pendingRequest());

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> service.joinByCode(1, inviteCodeVO()));

        assertEquals("你的入组申请正在等待组长审核", exception.getMessage());
        verify(joinRequestMapper, never()).insert(any(StudyGroupJoinRequest.class));
    }

    @Test
    void memberCannotUpdateGroupSettings() {
        when(memberMapper.selectOne(any()))
                .thenReturn(member(11, 1, StudyGroupMember.ROLE_MEMBER));
        StudyGroupSettingsUpdateVO vo = new StudyGroupSettingsUpdateVO();
        vo.setPublicVisible(true);
        vo.setJoinApproval(true);

        SecurityException exception = assertThrows(SecurityException.class,
                () -> service().updateSettings(1, 10, vo));

        assertEquals("只有组长可以管理小组设置", exception.getMessage());
    }

    @Test
    void ownerApprovingRequestAddsMember() {
        StudyGroupMapper groupMapper = mock(StudyGroupMapper.class);
        StudyGroupServiceImpl service = service();
        ReflectionTestUtils.setField(service, "baseMapper", groupMapper);
        when(memberMapper.selectOne(any())).thenReturn(member(11, 1, StudyGroupMember.ROLE_OWNER));
        when(groupMapper.selectById(10)).thenReturn(group(true));
        StudyGroupJoinRequest request = pendingRequest();
        when(joinRequestMapper.selectById(5)).thenReturn(request);

        service.handleJoinRequest(1, 10, 5, true);

        assertEquals(StudyGroupJoinRequest.STATUS_APPROVED, request.getStatus());
        verify(memberMapper).insert(any(StudyGroupMember.class));
    }

    private StudyGroup group(boolean joinApproval) {
        StudyGroup group = new StudyGroup();
        group.setId(10);
        group.setName("重构测试小组");
        group.setOwnerId(7);
        group.setInviteCode("ABCDEFGH");
        group.setJoinApproval(joinApproval);
        return group;
    }

    private StudyGroupJoinRequest pendingRequest() {
        StudyGroupJoinRequest request = new StudyGroupJoinRequest();
        request.setId(5);
        request.setGroupId(10);
        request.setAccountId(2);
        request.setStatus(StudyGroupJoinRequest.STATUS_PENDING);
        return request;
    }

    private StudyGroupJoinVO inviteCodeVO() {
        StudyGroupJoinVO vo = new StudyGroupJoinVO();
        vo.setInviteCode("ABCDEFGH");
        return vo;
    }
}
