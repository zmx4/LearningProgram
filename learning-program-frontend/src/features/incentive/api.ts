import { get, post } from '@/net'
import type { CheckInStatus } from './types'

export function fetchCheckInStatus(year: number, month: number, success: (data: CheckInStatus) => void,
                                   failure: () => void) {
  get<CheckInStatus>(`/api/check-in?year=${year}&month=${month}`, success, failure)
}

export function checkInToday(success: () => void) {
  post('/api/check-in', null, success)
}
