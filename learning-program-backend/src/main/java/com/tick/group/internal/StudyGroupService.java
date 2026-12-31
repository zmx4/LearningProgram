package com.tick.group.internal;

import com.tick.group.internal.task.GroupTaskService;
import com.tick.group.web.request.GroupMessageCreateVO;
import com.tick.group.web.request.StudyGroupCreateVO;
import com.tick.group.web.request.StudyGroupJoinVO;
import com.tick.group.web.request.StudyGroupSettingsUpdateVO;
import com.tick.group.web.response.GroupJoinRequestVO;
import com.tick.group.web.response.GroupJoinResultVO;
import com.tick.group.web.response.GroupMessageVO;
import com.tick.group.web.response.PublicGroupVO;
import com.tick.group.web.response.StudyGroupDetailVO;
import com.tick.group.web.response.StudyGroupVO;

import java.util.List;

/**
 * 学习小组服务：创建/加入小组、邀请码入群与聊天消息。
 * 一个人可以加入或创建多个小组；非成员不可查看小组内容与成员。
 * 学习任务相关接口见 {@link GroupTaskService}。
 */
public interface StudyGroupService {
    /**
     * 当前用户加入（含创建）的全部小组，按创建时间倒序。
     */
    List<StudyGroupVO> listMyGroups(Integer accountId);

    /**
     * 组长开启了公开可见的小组，按创建时间倒序；keyword 按小组名称模糊匹配。
     */
    List<PublicGroupVO> listPublicGroups(Integer accountId, String keyword);

    /**
     * 创建小组：生成唯一邀请码，创建者自动成为组长。
     */
    StudyGroupVO createGroup(Integer accountId, StudyGroupCreateVO vo);

    /**
     * 通过邀请码加入小组。小组开启加入审核时只提交申请，返回 status = pending；
     * 已在组内、已有待审核申请或邀请码无效时抛 {@link IllegalArgumentException}。
     */
    GroupJoinResultVO joinByCode(Integer accountId, StudyGroupJoinVO vo);

    /**
     * 申请加入公开小组。小组不存在或未公开时抛 {@link com.tick.exception.NotFoundException}，
     * 其余行为与 {@link #joinByCode} 一致。
     */
    GroupJoinResultVO applyToGroup(Integer accountId, Integer groupId);

    /**
     * 组长修改「公开可见」与「加入审核」两个开关。
     */
    StudyGroupVO updateSettings(Integer accountId, Integer groupId, StudyGroupSettingsUpdateVO vo);

    /**
     * 小组内待处理的入组申请，仅组长可见。
     */
    List<GroupJoinRequestVO> listJoinRequests(Integer accountId, Integer groupId);

    /**
     * 组长同意或拒绝一条待处理的入组申请。
     */
    void handleJoinRequest(Integer accountId, Integer groupId, Integer requestId, boolean approve);

    /**
     * 小组详情（含成员列表），仅成员可见，非成员返回 null。
     */
    StudyGroupDetailVO getDetail(Integer accountId, Integer groupId);

    /**
     * 聊天区消息（最近若干条，按时间正序），仅成员可见，非成员返回 null。
     */
    List<GroupMessageVO> listMessages(Integer accountId, Integer groupId);

    /**
     * 发布普通消息，组长组员均可，仅成员可发，非成员返回 null。
     */
    GroupMessageVO postMessage(Integer accountId, Integer groupId, GroupMessageCreateVO vo);

    /**
     * 退出小组：普通成员直接退出；组长退出即解散小组（成员与消息级联删除）。
     * 非成员返回 false。
     */
    boolean leaveGroup(Integer accountId, Integer groupId);

    /**
     * 组长移除组员（不能移除自己）。小组不存在或当前用户不是成员时抛
     * {@link com.tick.exception.NotFoundException}，非组长抛 {@link SecurityException}，
     * 目标不在组内抛 {@link com.tick.exception.NotFoundException}，移除自己抛 {@link IllegalArgumentException}。
     */
    void removeMember(Integer accountId, Integer groupId, Integer memberAccountId);
}
