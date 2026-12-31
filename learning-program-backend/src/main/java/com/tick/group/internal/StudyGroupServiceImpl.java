package com.tick.group.internal;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.tick.contracts.LearningActivityRecorded;
import com.tick.exception.NotFoundException;
import com.tick.group.internal.persistence.GroupMemberVisit;
import com.tick.group.internal.persistence.GroupMemberVisitMapper;
import com.tick.group.internal.persistence.StudyGroup;
import com.tick.group.internal.persistence.StudyGroupJoinRequest;
import com.tick.group.internal.persistence.StudyGroupJoinRequestMapper;
import com.tick.group.internal.persistence.StudyGroupMapper;
import com.tick.group.internal.persistence.StudyGroupMember;
import com.tick.group.internal.persistence.StudyGroupMemberMapper;
import com.tick.group.internal.persistence.StudyGroupMessage;
import com.tick.group.internal.persistence.StudyGroupMessageMapper;
import com.tick.group.internal.task.GroupTaskServiceImpl;
import com.tick.group.web.request.GroupMessageCreateVO;
import com.tick.group.web.request.StudyGroupCreateVO;
import com.tick.group.web.request.StudyGroupJoinVO;
import com.tick.group.web.request.StudyGroupSettingsUpdateVO;
import com.tick.group.web.response.GroupJoinRequestVO;
import com.tick.group.web.response.GroupJoinResultVO;
import com.tick.group.web.response.GroupMemberVO;
import com.tick.group.web.response.GroupMessageVO;
import com.tick.group.web.response.PublicGroupVO;
import com.tick.group.web.response.StudyGroupDetailVO;
import com.tick.group.web.response.StudyGroupVO;
import com.tick.identity.api.AccountDirectory.DisplayAccount;
import com.tick.notification.api.NotificationMessage;
import com.tick.notification.api.NotificationWriter;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 学习小组服务实现：小组、成员与聊天消息。组长也占一行成员记录（role = owner），
 * 消息与成员的用户名批量换取，避免逐条查库。学习任务由 {@link GroupTaskServiceImpl} 负责。
 */
@Service
public class StudyGroupServiceImpl extends ServiceImpl<StudyGroupMapper, StudyGroup>
        implements StudyGroupService {
    private static final int MAX_NAME_LENGTH = 50;
    private static final int MAX_CONTENT_LENGTH = 2000;
    private static final int MESSAGE_LIMIT = 200;
    private static final int PUBLIC_GROUP_LIMIT = 100;
    private static final int INVITE_CODE_LENGTH = 8;
    /** 去除易混淆字符的邀请码字母表 */
    private static final String INVITE_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private final SecureRandom random = new SecureRandom();

    private final StudyGroupMemberMapper memberMapper;
    private final StudyGroupMessageMapper messageMapper;
    private final GroupMemberVisitMapper visitMapper;
    private final StudyGroupJoinRequestMapper joinRequestMapper;
    private final StudyGroupMemberQuery memberQuery;
    private final NotificationWriter notificationWriter;
    private final ApplicationEventPublisher eventPublisher;

    public StudyGroupServiceImpl(StudyGroupMemberMapper memberMapper,
                                 StudyGroupMessageMapper messageMapper,
                                 GroupMemberVisitMapper visitMapper,
                                 StudyGroupJoinRequestMapper joinRequestMapper,
                                 StudyGroupMemberQuery memberQuery,
                                 NotificationWriter notificationWriter,
                                 ApplicationEventPublisher eventPublisher) {
        this.memberMapper = memberMapper;
        this.messageMapper = messageMapper;
        this.visitMapper = visitMapper;
        this.joinRequestMapper = joinRequestMapper;
        this.memberQuery = memberQuery;
        this.notificationWriter = notificationWriter;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public List<StudyGroupVO> listMyGroups(Integer accountId) {
        List<StudyGroupMember> memberships = memberMapper.selectList(
                new LambdaQueryWrapper<StudyGroupMember>()
                        .eq(StudyGroupMember::getAccountId, accountId));
        if (memberships.isEmpty()) {
            return List.of();
        }
        Map<Integer, String> roleByGroup = memberships.stream()
                .collect(Collectors.toMap(StudyGroupMember::getGroupId, StudyGroupMember::getRole));
        List<StudyGroup> groups = listByIds(roleByGroup.keySet()).stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .toList();
        Map<Integer, Long> memberCounts = memberQuery.memberCounts(roleByGroup.keySet());
        Map<Integer, String> names = memberQuery.usernames(groups.stream().map(StudyGroup::getOwnerId).toList());
        return groups.stream()
                .map(group -> toVO(group, roleByGroup.get(group.getId()),
                        names.get(group.getOwnerId()),
                        memberCounts.getOrDefault(group.getId(), 0L).intValue()))
                .toList();
    }

    @Override
    public List<PublicGroupVO> listPublicGroups(Integer accountId, String keyword) {
        LambdaQueryWrapper<StudyGroup> wrapper = new LambdaQueryWrapper<StudyGroup>()
                .eq(StudyGroup::getPublicVisible, true)
                .orderByDesc(StudyGroup::getCreatedAt)
                .last("LIMIT " + PUBLIC_GROUP_LIMIT);
        String trimmed = keyword == null ? "" : keyword.trim();
        if (!trimmed.isEmpty()) {
            wrapper.like(StudyGroup::getName, trimmed);
        }
        List<StudyGroup> groups = list(wrapper);
        if (groups.isEmpty()) {
            return List.of();
        }
        List<Integer> groupIds = groups.stream().map(StudyGroup::getId).toList();
        Map<Integer, Long> memberCounts = memberQuery.memberCounts(groupIds);
        Map<Integer, String> ownerNames = memberQuery.usernames(groups.stream().map(StudyGroup::getOwnerId).toList());
        Set<Integer> joinedGroupIds = memberQuery.membershipsOf(accountId).stream()
                .map(StudyGroupMember::getGroupId)
                .collect(Collectors.toSet());
        Set<Integer> pendingGroupIds = joinRequestMapper.selectList(
                        new LambdaQueryWrapper<StudyGroupJoinRequest>()
                                .eq(StudyGroupJoinRequest::getAccountId, accountId)
                                .eq(StudyGroupJoinRequest::getStatus, StudyGroupJoinRequest.STATUS_PENDING))
                .stream()
                .map(StudyGroupJoinRequest::getGroupId)
                .collect(Collectors.toSet());
        return groups.stream()
                .map(group -> new PublicGroupVO(
                        group.getId(),
                        group.getName(),
                        group.getOwnerId(),
                        ownerNames.get(group.getOwnerId()),
                        memberCounts.getOrDefault(group.getId(), 0L).intValue(),
                        Boolean.TRUE.equals(group.getJoinApproval()),
                        group.getCreatedAt(),
                        joinedGroupIds.contains(group.getId()),
                        pendingGroupIds.contains(group.getId())))
                .toList();
    }

    @Override
    @Transactional
    public StudyGroupVO createGroup(Integer accountId, StudyGroupCreateVO vo) {
        String name = normalizeName(vo == null ? null : vo.getName());
        StudyGroup group = new StudyGroup();
        group.setName(name);
        group.setOwnerId(accountId);
        group.setInviteCode(generateInviteCode());
        group.setPublicVisible(vo != null && Boolean.TRUE.equals(vo.getPublicVisible()));
        group.setJoinApproval(vo != null && Boolean.TRUE.equals(vo.getJoinApproval()));
        group.setCreatedAt(LocalDateTime.now());
        save(group);

        StudyGroupMember owner = new StudyGroupMember();
        owner.setGroupId(group.getId());
        owner.setAccountId(accountId);
        owner.setRole(StudyGroupMember.ROLE_OWNER);
        owner.setJoinedAt(LocalDateTime.now());
        memberMapper.insert(owner);

        return toVO(group, StudyGroupMember.ROLE_OWNER,
                memberQuery.usernames(List.of(accountId)).get(accountId), 1);
    }

    @Override
    @Transactional
    public GroupJoinResultVO joinByCode(Integer accountId, StudyGroupJoinVO vo) {
        String code = vo == null || vo.getInviteCode() == null ? "" : vo.getInviteCode().trim().toUpperCase();
        if (code.isEmpty()) {
            throw new IllegalArgumentException("邀请码不能为空");
        }
        StudyGroup group = query().eq("invite_code", code).one();
        if (group == null) {
            throw new IllegalArgumentException("邀请码无效");
        }
        return submitJoin(group, accountId);
    }

    @Override
    @Transactional
    public GroupJoinResultVO applyToGroup(Integer accountId, Integer groupId) {
        StudyGroup group = getById(groupId);
        if (group == null || !Boolean.TRUE.equals(group.getPublicVisible())) {
            throw new NotFoundException("小组不存在或未公开");
        }
        return submitJoin(group, accountId);
    }

    /**
     * 加入小组的统一入口：开启审核时只落一条待处理申请，否则直接写入成员表。
     */
    private GroupJoinResultVO submitJoin(StudyGroup group, Integer accountId) {
        if (memberQuery.membership(group.getId(), accountId) != null) {
            throw new IllegalArgumentException("你已经在该小组中");
        }
        String ownerName = memberQuery.usernames(List.of(group.getOwnerId())).get(group.getOwnerId());
        if (Boolean.TRUE.equals(group.getJoinApproval())) {
            createJoinRequest(group, accountId);
            return new GroupJoinResultVO(GroupJoinResultVO.STATUS_PENDING,
                    toVO(group, null, ownerName, (int) memberQuery.memberCount(group.getId())));
        }
        if (!insertMember(group.getId(), accountId)) {
            throw new IllegalArgumentException("你已经在该小组中");
        }
        String memberName = memberQuery.usernames(List.of(accountId)).get(accountId);
        notificationWriter.send(group.getOwnerId(), new NotificationMessage("有新成员加入学习小组",
                (memberName == null ? "新成员" : memberName) + " 加入了 " + group.getName(),
                "/groups/" + group.getId(), "group_member_joined"));
        return new GroupJoinResultVO(GroupJoinResultVO.STATUS_JOINED,
                toVO(group, StudyGroupMember.ROLE_MEMBER, ownerName,
                        (int) memberQuery.memberCount(group.getId())));
    }

    /**
     * 写入组员记录，已在组内（唯一键冲突）时返回 false。
     */
    private boolean insertMember(Integer groupId, Integer accountId) {
        StudyGroupMember member = new StudyGroupMember();
        member.setGroupId(groupId);
        member.setAccountId(accountId);
        member.setRole(StudyGroupMember.ROLE_MEMBER);
        member.setJoinedAt(LocalDateTime.now());
        try {
            memberMapper.insert(member);
            return true;
        } catch (DuplicateKeyException exception) {
            return false;
        }
    }

    /**
     * 提交入组申请：已有 pending 记录时拒绝重复提交，被拒绝或已退组的历史记录直接重置为 pending。
     */
    private void createJoinRequest(StudyGroup group, Integer accountId) {
        StudyGroupJoinRequest existing = joinRequestMapper.selectOne(
                new LambdaQueryWrapper<StudyGroupJoinRequest>()
                        .eq(StudyGroupJoinRequest::getGroupId, group.getId())
                        .eq(StudyGroupJoinRequest::getAccountId, accountId));
        if (existing != null && StudyGroupJoinRequest.STATUS_PENDING.equals(existing.getStatus())) {
            throw new IllegalArgumentException("你的入组申请正在等待组长审核");
        }
        LocalDateTime now = LocalDateTime.now();
        if (existing == null) {
            StudyGroupJoinRequest request = new StudyGroupJoinRequest();
            request.setGroupId(group.getId());
            request.setAccountId(accountId);
            request.setStatus(StudyGroupJoinRequest.STATUS_PENDING);
            request.setCreatedAt(now);
            try {
                joinRequestMapper.insert(request);
            } catch (DuplicateKeyException exception) {
                throw new IllegalArgumentException("你的入组申请正在等待组长审核");
            }
        } else {
            existing.setStatus(StudyGroupJoinRequest.STATUS_PENDING);
            existing.setCreatedAt(now);
            existing.setDecidedAt(null);
            joinRequestMapper.updateById(existing);
        }
        String applicant = memberQuery.usernames(List.of(accountId)).get(accountId);
        notificationWriter.send(group.getOwnerId(), new NotificationMessage("有新的入组申请",
                (applicant == null ? "新用户" : applicant) + " 申请加入 " + group.getName(),
                "/groups/" + group.getId(), "group_join_request"));
    }

    @Override
    public StudyGroupVO updateSettings(Integer accountId, Integer groupId, StudyGroupSettingsUpdateVO vo) {
        StudyGroup group = requireOwnedGroup(accountId, groupId);
        if (vo == null || vo.getPublicVisible() == null || vo.getJoinApproval() == null) {
            throw new IllegalArgumentException("请同时指定公开可见与加入审核的开关");
        }
        group.setPublicVisible(vo.getPublicVisible());
        group.setJoinApproval(vo.getJoinApproval());
        updateById(group);
        return toVO(group, StudyGroupMember.ROLE_OWNER,
                memberQuery.usernames(List.of(group.getOwnerId())).get(group.getOwnerId()),
                (int) memberQuery.memberCount(groupId));
    }

    @Override
    public List<GroupJoinRequestVO> listJoinRequests(Integer accountId, Integer groupId) {
        requireOwnedGroup(accountId, groupId);
        List<StudyGroupJoinRequest> requests = joinRequestMapper.selectList(
                new LambdaQueryWrapper<StudyGroupJoinRequest>()
                        .eq(StudyGroupJoinRequest::getGroupId, groupId)
                        .eq(StudyGroupJoinRequest::getStatus, StudyGroupJoinRequest.STATUS_PENDING)
                        .orderByAsc(StudyGroupJoinRequest::getCreatedAt));
        Map<Integer, DisplayAccount> accounts = memberQuery.accounts(
                requests.stream().map(StudyGroupJoinRequest::getAccountId).toList());
        return requests.stream()
                .map(request -> {
                    DisplayAccount account = accounts.get(request.getAccountId());
                    return new GroupJoinRequestVO(
                            request.getId(),
                            request.getAccountId(),
                            account == null ? null : account.username(),
                            account == null ? null : account.avatar(),
                            request.getCreatedAt());
                })
                .toList();
    }

    @Override
    @Transactional
    public void handleJoinRequest(Integer accountId, Integer groupId, Integer requestId, boolean approve) {
        StudyGroup group = requireOwnedGroup(accountId, groupId);
        StudyGroupJoinRequest request = joinRequestMapper.selectById(requestId);
        if (request == null || !groupId.equals(request.getGroupId())
                || !StudyGroupJoinRequest.STATUS_PENDING.equals(request.getStatus())) {
            throw new NotFoundException("该申请不存在或已处理");
        }
        request.setStatus(approve ? StudyGroupJoinRequest.STATUS_APPROVED : StudyGroupJoinRequest.STATUS_REJECTED);
        request.setDecidedAt(LocalDateTime.now());
        joinRequestMapper.updateById(request);
        if (approve) {
            insertMember(groupId, request.getAccountId());
            notificationWriter.send(request.getAccountId(), new NotificationMessage("入组申请已通过",
                    "你已加入 " + group.getName(), "/groups/" + group.getId(), "group_join_approved"));
        } else {
            notificationWriter.send(request.getAccountId(), new NotificationMessage("入组申请未通过",
                    "组长未通过你加入 " + group.getName() + " 的申请", "/groups", "group_join_rejected"));
        }
    }

    /**
     * 校验当前用户是该组组长并返回小组，组长专属操作共用。
     */
    private StudyGroup requireOwnedGroup(Integer accountId, Integer groupId) {
        StudyGroupMember self = memberQuery.membership(groupId, accountId);
        if (self == null) {
            throw new NotFoundException("小组不存在或你不是小组成员");
        }
        if (!StudyGroupMember.ROLE_OWNER.equals(self.getRole())) {
            throw new SecurityException("只有组长可以管理小组设置");
        }
        StudyGroup group = getById(groupId);
        if (group == null) {
            throw new NotFoundException("小组不存在或你不是小组成员");
        }
        return group;
    }

    @Override
    @Transactional
    public StudyGroupDetailVO getDetail(Integer accountId, Integer groupId) {
        StudyGroup group = getById(groupId);
        StudyGroupMember self = group == null ? null : memberQuery.membership(groupId, accountId);
        if (group == null || self == null) {
            return null;
        }
        // 记录本次访问，供 member_visit 类型任务项判定"任务发布后组员已访问小组"
        recordVisit(groupId, accountId);
        eventPublisher.publishEvent(new LearningActivityRecorded(accountId));
        List<StudyGroupMember> members = memberQuery.membersOf(groupId);
        Map<Integer, DisplayAccount> accounts = memberQuery.accounts(
                members.stream().map(StudyGroupMember::getAccountId).toList());
        List<GroupMemberVO> memberVOs = members.stream()
                .map(member -> {
                    DisplayAccount account = accounts.get(member.getAccountId());
                    return new GroupMemberVO(
                            member.getAccountId(),
                            account == null ? null : account.username(),
                            member.getRole(),
                            member.getJoinedAt(),
                            account == null ? null : account.avatar());
                })
                .toList();
        DisplayAccount owner = accounts.get(group.getOwnerId());
        StudyGroupVO groupVO = toVO(group, self.getRole(),
                owner == null ? null : owner.username(), members.size());
        return new StudyGroupDetailVO(groupVO, memberVOs);
    }

    @Override
    public List<GroupMessageVO> listMessages(Integer accountId, Integer groupId) {
        if (memberQuery.membership(groupId, accountId) == null) {
            return null;
        }
        List<StudyGroupMessage> recent = messageMapper.selectList(
                new LambdaQueryWrapper<StudyGroupMessage>()
                        .eq(StudyGroupMessage::getGroupId, groupId)
                        .orderByDesc(StudyGroupMessage::getId)
                        .last("LIMIT " + MESSAGE_LIMIT));
        Collections.reverse(recent);
        Map<Integer, DisplayAccount> accounts = memberQuery.accounts(
                recent.stream().map(StudyGroupMessage::getAccountId).toList());
        Map<Integer, String> roles = memberQuery.memberRoles(groupId);
        return recent.stream()
                .map(message -> toMessageVO(message, accounts.get(message.getAccountId()),
                        roles.get(message.getAccountId())))
                .toList();
    }

    @Override
    public GroupMessageVO postMessage(Integer accountId, Integer groupId, GroupMessageCreateVO vo) {
        StudyGroupMember self = memberQuery.membership(groupId, accountId);
        if (self == null) {
            return null;
        }
        String content = normalizeContent(vo == null ? null : vo.getContent());
        StudyGroupMessage message = saveMessage(groupId, accountId, StudyGroupMessage.TYPE_TEXT, null, content);
        return toMessageVO(message, memberQuery.accounts(List.of(accountId)).get(accountId), self.getRole());
    }

    @Override
    @Transactional
    public boolean leaveGroup(Integer accountId, Integer groupId) {
        StudyGroupMember self = memberQuery.membership(groupId, accountId);
        if (self == null) {
            return false;
        }
        if (StudyGroupMember.ROLE_OWNER.equals(self.getRole())) {
            // 组长退出即解散小组，成员、消息、任务项与访问记录随外键级联删除
            removeById(groupId);
        } else {
            memberMapper.deleteById(self.getId());
        }
        return true;
    }

    @Override
    public void removeMember(Integer accountId, Integer groupId, Integer memberAccountId) {
        StudyGroupMember self = memberQuery.membership(groupId, accountId);
        if (self == null) {
            throw new NotFoundException("小组不存在或你不是小组成员");
        }
        if (!StudyGroupMember.ROLE_OWNER.equals(self.getRole())) {
            throw new SecurityException("只有组长可以移除组员");
        }
        if (accountId.equals(memberAccountId)) {
            throw new IllegalArgumentException("不能移除自己");
        }
        StudyGroupMember target = memberQuery.membership(groupId, memberAccountId);
        if (target == null) {
            throw new NotFoundException("该成员不在小组中");
        }
        memberMapper.deleteById(target.getId());
    }

    /**
     * 记录成员访问小组详情页的时间，已存在则刷新。
     */
    private void recordVisit(Integer groupId, Integer accountId) {
        GroupMemberVisit existing = visitMapper.selectOne(
                new LambdaQueryWrapper<GroupMemberVisit>()
                        .eq(GroupMemberVisit::getGroupId, groupId)
                        .eq(GroupMemberVisit::getAccountId, accountId));
        LocalDateTime now = LocalDateTime.now();
        if (existing == null) {
            GroupMemberVisit visit = new GroupMemberVisit();
            visit.setGroupId(groupId);
            visit.setAccountId(accountId);
            visit.setLastVisitAt(now);
            try {
                visitMapper.insert(visit);
            } catch (DuplicateKeyException ignored) {
                // 并发首次访问，唯一键兜底，忽略即可
            }
        } else {
            existing.setLastVisitAt(now);
            visitMapper.updateById(existing);
        }
    }

    private StudyGroupMessage saveMessage(Integer groupId, Integer accountId, String type,
                                          String title, String content) {
        StudyGroupMessage message = new StudyGroupMessage();
        message.setGroupId(groupId);
        message.setAccountId(accountId);
        message.setType(type);
        message.setTitle(title);
        message.setContent(content);
        message.setCreatedAt(LocalDateTime.now());
        messageMapper.insert(message);
        return message;
    }

    private String normalizeName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("小组名称不能为空且不超过 " + MAX_NAME_LENGTH + " 字");
        }
        return trimmed;
    }

    private String normalizeContent(String content) {
        String trimmed = content == null ? "" : content.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException("内容不能为空且不超过 " + MAX_CONTENT_LENGTH + " 字");
        }
        return trimmed;
    }

    /**
     * 生成不重复的邀请码，撞码时重试。
     */
    private String generateInviteCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder code = new StringBuilder(INVITE_CODE_LENGTH);
            for (int i = 0; i < INVITE_CODE_LENGTH; i++) {
                code.append(INVITE_CODE_ALPHABET.charAt(random.nextInt(INVITE_CODE_ALPHABET.length())));
            }
            if (query().eq("invite_code", code.toString()).count() == 0) {
                return code.toString();
            }
        }
        throw new IllegalStateException("邀请码生成失败，请重试");
    }

    private StudyGroupVO toVO(StudyGroup group, String role, String ownerName, int memberCount) {
        return new StudyGroupVO(
                group.getId(),
                group.getName(),
                group.getOwnerId(),
                ownerName,
                group.getInviteCode(),
                memberCount,
                role,
                Boolean.TRUE.equals(group.getPublicVisible()),
                Boolean.TRUE.equals(group.getJoinApproval()),
                group.getCreatedAt());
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