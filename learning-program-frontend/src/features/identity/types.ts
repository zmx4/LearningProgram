export interface AdminUser {
  id: number
  username: string
  email: string
  phone: string
  role: string
  registerDate: string
}

export interface BatchCreateError {
  index: number
  message: string
}

export interface BatchCreateResult {
  createdCount: number
  failedCount: number
  errors: BatchCreateError[]
}

export interface ResetPasswordResult {
  username: string
  password: string
}

export interface UserInfo {
  username: string
  bio: string
  avatar: string | null
}

export interface BatchAccount {
  username: string
  email: string
  password: string
}

export interface TwoFactorStatus {
  enabled: boolean
  emailVerificationRequired: boolean
  email: string
}

export interface TwoFactorSetup {
  secret: string
  qrCodeUrl: string
}
