import { del, get, post, publicGet, publicPost, put } from '@/net'
import type { ProfileData } from '@/utils/profile'
import type {
  AdminUser, BatchAccount, BatchCreateResult, ResetPasswordResult, TwoFactorSetup, TwoFactorStatus, UserInfo,
} from './types'

type Failure = (message: string, status?: number) => void
type ProfileCallback = (data: ProfileData) => void
type EmailCode = { email: string; code: string }

export function requestEmailCode(email: string, type: 'register' | 'reset' | '2fa', success: () => void,
                                 failure?: Failure, error?: (error: unknown) => void) {
  const url = `/api/auth/ask-code?email=${encodeURIComponent(email)}&type=${type}`
  // 找回密码沿用原请求的会话与错误处理，注册和两步验证走公开请求。
  if (type === 'reset') return get(url, success, failure)
  publicGet(url, success, failure, error)
}

export function registerAccount(payload: EmailCode & { username: string; password: string },
                                success: () => void, failure: Failure) {
  publicPost('/api/auth/register', payload, success, failure)
}

export function confirmResetCode(payload: EmailCode, success: () => void) {
  post('/api/auth/reset-confirm', payload, success)
}

export function resetAccountPassword(payload: EmailCode & { password: string }, success: () => void) {
  post('/api/auth/reset-password', payload, success)
}

export function fetchProfile(success: ProfileCallback, failure?: Failure) {
  get<ProfileData>('/api/profile', success, failure)
}

export function updateProfile(payload: Pick<ProfileData, 'username' | 'email' | 'phone' | 'bio'>,
                              success: ProfileCallback, failure: Failure) {
  put<ProfileData>('/api/profile', payload, success, failure)
}

export function uploadAvatar(payload: FormData, success: ProfileCallback, failure: Failure) {
  post<ProfileData>('/api/profile/avatar', payload, success, failure)
}

export function deleteAvatar(success: ProfileCallback) {
  del<ProfileData>('/api/profile/avatar', null, success)
}

export function fetchUser(id: string, success: (data: UserInfo) => void, failure: Failure) {
  get<UserInfo>(`/api/user/${encodeURIComponent(id)}`, success, failure)
}

export function fetchTwoFactorStatus(success: (data: TwoFactorStatus) => void) {
  get<TwoFactorStatus>('/api/profile/2fa', success)
}

export function startTwoFactorSetup(emailCode: string, success: (data: TwoFactorSetup) => void, failure: Failure) {
  post<TwoFactorSetup>('/api/profile/2fa/setup', { emailCode }, success, failure)
}

export function activateTwoFactor(code: number, success: () => void, failure: Failure) {
  post('/api/profile/2fa/enable', { code }, success, failure)
}

export function deactivateTwoFactor(success: () => void) {
  del('/api/profile/2fa', null, success)
}

export function changeAccountPassword(oldPassword: string, newPassword: string, success: () => void, failure: Failure) {
  put('/api/profile/password', { oldPassword, newPassword }, success, failure)
}

const users = '/api/admin/users'

export function fetchAdminUsers(success: (data: AdminUser[]) => void, failure?: Failure) {
  get<AdminUser[]>(users, success, failure)
}

export function updateUserRole(id: number, role: string, success: () => void) {
  put(`${users}/${id}/role`, { role }, success)
}

export function deleteUser(id: number, success: () => void) {
  del(`${users}/${id}`, null, success)
}

export function resetUserPassword(id: number, success: (data: ResetPasswordResult) => void) {
  put<ResetPasswordResult>(`${users}/${id}/password`, null, success)
}

export function createUsers(accounts: BatchAccount[], success: (data: BatchCreateResult) => void, failure: Failure) {
  post<BatchCreateResult>(`${users}/batch`, { accounts }, success, failure)
}
