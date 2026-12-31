export interface LeaderboardEntry {
  rank: number
  accountId: number
  username: string
  value: number
  rankedUsers: number
}

export interface Leaderboard {
  metric: string
  metricLabel: string
  unit: string
  limit: number
  rankedUsers: number
  entries: LeaderboardEntry[]
  me: LeaderboardEntry | null
}

export interface MetricOption {
  code: string
  label: string
  unit: string
}
