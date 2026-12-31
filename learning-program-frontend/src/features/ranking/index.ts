import type { RouteRecordRaw } from 'vue-router'

export const rankingRoutes: RouteRecordRaw[] = [
  {
    path: '',
    name: 'leaderboard',
    component: () => import('./pages/LeaderboardPage.vue'),
    meta: { title: '排行榜' },
  },
]
