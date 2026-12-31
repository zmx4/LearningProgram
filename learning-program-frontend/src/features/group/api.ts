import { del, get, post, put } from '@/net'
import type {
  GroupDetail, GroupJoinRequest, GroupJoinResult, GroupMessage, GroupOverview, GroupSettings,
  GroupSummary, GroupTask, MemberDetail, PublicGroup, TaskPayload, TaskProgressMatrix,
} from './types'

type Failure = (message: string, status?: number) => void
const groups = '/api/groups'

export function fetchGroupOverview(success: (data: GroupOverview) => void, failure?: Failure) {
  get<GroupOverview>(`${groups}/overview`, success, failure)
}

export function discoverGroups(keyword: string, success: (data: PublicGroup[]) => void, failure?: Failure) {
  const query = keyword ? '?keyword=' + encodeURIComponent(keyword) : ''
  get<PublicGroup[]>(`${groups}/discover${query}`, success, failure)
}

export function fetchMyGroups(success: (data: GroupSummary[]) => void, failure?: Failure) {
  get<GroupSummary[]>(groups, success, failure)
}

export function createStudyGroup(payload: GroupSettings & { name: string },
                                 success: (data: GroupSummary) => void, failure?: Failure) {
  post<GroupSummary>(groups, payload, success, failure)
}

export function joinByCode(inviteCode: string, success: (data: GroupJoinResult) => void, failure?: Failure) {
  post<GroupJoinResult>(`${groups}/join`, { inviteCode }, success, failure)
}

export function applyToGroup(groupId: number, success: (data: GroupJoinResult) => void, failure?: Failure) {
  post<GroupJoinResult>(`${groups}/${groupId}/apply`, {}, success, failure)
}

export function fetchGroup(groupId: number, success: (data: GroupDetail) => void, failure?: Failure) {
  get<GroupDetail>(`${groups}/${groupId}`, success, failure)
}

export function fetchGroupTasks(groupId: number, success: (data: GroupTask[]) => void, failure?: Failure) {
  get<GroupTask[]>(`${groups}/${groupId}/tasks`, success, failure)
}

export function fetchMessages(groupId: number, success: (data: GroupMessage[]) => void, failure?: Failure) {
  get<GroupMessage[]>(`${groups}/${groupId}/messages`, success, failure)
}

export function sendGroupMessage(groupId: number, content: string,
                                 success: (data: GroupMessage) => void, failure?: Failure) {
  post<GroupMessage>(`${groups}/${groupId}/messages`, { content }, success, failure)
}

export function publishGroupTask(groupId: number, payload: TaskPayload,
                                 success: (data: GroupMessage) => void, failure?: Failure) {
  post<GroupMessage>(`${groups}/${groupId}/tasks`, payload, success, failure)
}

export function completeTaskItem(groupId: number, taskId: number, itemId: number,
                                 success: (data: GroupTask) => void, failure?: Failure) {
  post<GroupTask>(`${groups}/${groupId}/tasks/${taskId}/items/${itemId}/complete`, {}, success, failure)
}

export function fetchTaskProgress(groupId: number, taskId: number,
                                  success: (data: TaskProgressMatrix) => void, failure?: Failure) {
  get<TaskProgressMatrix>(`${groups}/${groupId}/tasks/${taskId}/progress`, success, failure)
}

export function fetchMemberDetail(groupId: number, memberId: number,
                                  success: (data: MemberDetail) => void, failure?: Failure) {
  get<MemberDetail>(`${groups}/${groupId}/members/${memberId}`, success, failure)
}

export function leaveStudyGroup(groupId: number, success: () => void, failure?: Failure) {
  post<null>(`${groups}/${groupId}/leave`, {}, success, failure)
}

export function removeGroupMember(groupId: number, memberId: number, success: () => void, failure?: Failure) {
  del<null>(`${groups}/${groupId}/members/${memberId}`, {}, success, failure)
}

export function fetchJoinRequests(groupId: number, success: (data: GroupJoinRequest[]) => void, failure?: Failure) {
  get<GroupJoinRequest[]>(`${groups}/${groupId}/join-requests`, success, failure)
}

export function updateGroupSettings(groupId: number, payload: GroupSettings,
                                    success: (data: GroupSummary) => void, failure?: Failure) {
  put<GroupSummary>(`${groups}/${groupId}/settings`, payload, success, failure)
}

export function reviewJoinRequest(groupId: number, requestId: number, action: 'approve' | 'reject',
                                  success: () => void, failure?: Failure) {
  post<null>(`${groups}/${groupId}/join-requests/${requestId}/${action}`, {}, success, failure)
}
