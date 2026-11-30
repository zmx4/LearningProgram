package com.tick.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.tick.entity.dto.Account;
import com.tick.entity.dto.GroupMemberVisit;
import com.tick.entity.dto.StudyGroup;
import com.tick.entity.dto.StudyGroupMember;
import com.tick.entity.dto.StudyGroupMessage;
import com.tick.entity.vo.request.GroupMessageCreateVO;
import com.tick.entity.vo.request.StudyGroupCreateVO;
import com.tick.entity.vo.request.StudyGroupJoinVO;
import com.tick.entity.vo.response.GroupMemberVO;
import com.tick.entity.vo.response.GroupMessageVO;
import com.tick.entity.vo.response.StudyGroupDetailVO;
import com.tick.entity.vo.response.StudyGroupVO;
import com.tick.event.GroupLearningActivityEvent;
import com.tick.exception.NotFoundException;
import com.tick.mapper.GroupMemberVisitMapper;
import com.tick.mapper.StudyGroupMapper;
import com.tick.mapper.StudyGroupMemberMapper;
import com.tick.mapper.StudyGroupMessageMapper;
import com.tick.service.NotificationService;
import com.tick.service.StudyGroupService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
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
    private static final int INVITE_CODE_LENGTH = 8;
    /** 去除易混淆字符的邀请码字母表 */
    private static final String INVITE_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private final SecureRandom random = new SecureRandom();

    private final StudyGroupMemberMapper memberMapper;
    private final StudyGroupMessageMapper messageMapper;
    private final GroupMemberVisitMapper visitMapper;
    private final StudyGroupMemberQuery memberQuery;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher eventPublisher;

    public StudyGroupServiceImpl(StudyGroupMemberMapper memberMapper,
                                 StudyGroupMessageMapper messageMapper,
                                 GroupMemberVisitMapper visitMapper,
                                 StudyGroupMemberQuery memberQuery,
                                 NotificationService notificationService,
                                 ApplicationEventPublisher eventPublisher) {
        this.memberMapper = memberMapper;
        this.messageMapper = messageMapper;
        this.visitMapper = visitMapper;
        this.memberQuery = memberQuery;
        this.notificationService = notificationService;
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
    @Transactional
    public StudyGroupVO createGroup(Integer accountId, StudyGroupCreateVO vo) {
        String name = normalizeName(vo == null ? null : vo.getName());
        StudyGroup group = new StudyGroup();
        group.setName(name);
        group.setOwnerId(accountId);
        group.setInviteCode(generateInviteCode());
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
    public StudyGroupVO joinByCode(Integer accountId, StudyGroupJoinVO vo) {
        String code = vo == null || vo.getInviteCode() == null ? "" : vo.getInviteCode().trim().toUpperCase();
        if (code.isEmpty()) {
            throw new IllegalArgumentException("邀请码不能为空");
        }
        StudyGroup group = query().eq("invite_code", code).one();
        if (group == null) {
            throw new IllegalArgumentException("邀请码无效");
        }
        StudyGroupMember existing = memberQuery.membership(group.getId(), accountId);
        if (existing != null) {
            throw new IllegalArgumentException("你已经在该小组中");
        }
        StudyGroupMember member = new StudyGroupMember();
        member.setGroupId(group.getId());
        member.setAccountId(accountId);
        member.setRole(StudyGroupMember.ROLE_MEMBER);
        member.setJoinedAt(LocalDateTime.now());
        try {
            memberMapper.insert(member);
        } catch (DuplicateKeyException exception) {
            throw new IllegalArgumentException("你已经在该小组中");
        }
        String memberName = memberQuery.usernames(List.of(accountId)).get(accountId);
        notificationService.create(group.getOwnerId(), "有新成员加入学习小组",
                (memberName == null ? "新成员" : memberName) + " 加入了 " + group.getName(),
                "/groups/" + group.getId(), "group_member_joined");

        return toVO(group, StudyGroupMember.ROLE_MEMBER,
                memberQuery.usernames(List.of(group.getOwnerId())).get(group.getOwnerId()),
                (int) memberQuery.memberCount(group.getId()));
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
        eventPublisher.publishEvent(new GroupLearningActivityEvent(accountId));
        List<StudyGroupMember> members = memberQuery.membersOf(groupId);
        Map<Integer, Account> accounts = memberQuery.accounts(
                members.stream().map(StudyGroupMember::getAccountId).toList());
        List<GroupMemberVO> memberVOs = members.stream()
                .map(member -> {
                    Account account = accounts.get(member.getAccountId());
                    return new GroupMemberVO(
                            member.getAccountId(),
                            account == null ? null : account.getUsername(),
                            member.getRole(),
                            member.getJoinedAt(),
                            memberQuery.avatar(account));
                })
                .toList();
        Account owner = accounts.get(group.getOwnerId());
        StudyGroupVO groupVO = toVO(group, self.getRole(),
                owner == null ? null : owner.getUsername(), members.size());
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
        Map<Integer, Account> accounts = memberQuery.accounts(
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
                group.getCreatedAt());
    }

    private GroupMessageVO toMessageVO(StudyGroupMessage message, Account account, String role) {
        return new GroupMessageVO(
                message.getId(),
                message.getAccountId(),
                account == null ? null : account.getUsername(),
                role,
                message.getType(),
                message.getTitle(),
                message.getContent(),
                message.getCreatedAt(),
                memberQuery.avatar(account));
    }
}