export interface CheckInStatus {
  dates: string[]
  todayChecked: boolean
  streak: number
  points: number
  checkInCount: number
  monthPoints: number
  records: Array<{ date: string; points: number; streak: number }>
}
