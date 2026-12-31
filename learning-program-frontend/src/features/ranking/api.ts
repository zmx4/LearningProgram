import { get } from '@/net'
import type { Leaderboard, MetricOption } from './types'

export function fetchMetrics(success: (data: MetricOption[]) => void, failure: () => void) {
  get<MetricOption[]>('/api/leaderboard/metrics', success, failure)
}

export function fetchBoard(groupId: number | null, metric: string,
                           success: (data: Leaderboard) => void, failure: () => void) {
  const base = groupId === null ? '/api/leaderboard' : `/api/groups/${groupId}/leaderboard`
  get<Leaderboard>(`${base}?metric=${encodeURIComponent(metric)}&limit=20`, success, failure)
}
