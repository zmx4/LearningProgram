import type { RouteRecordRaw } from 'vue-router'

export {
  fetchDiscussionPosts,
  createDiscussionPost,
  fetchDiscussionPost,
  fetchDiscussionComments,
  createDiscussionComment,
  deleteDiscussionPost,
  deleteDiscussionComment,
} from './api'
export type {
  DiscussionPostSummary,
  DiscussionPostPage,
  DiscussionPostDetail,
  DiscussionComment,
} from './types'

export const discussionRoutes: RouteRecordRaw[] = [
  {
    path: '',
    name: 'discussions',
    component: () => import('./pages/DiscussionPage.vue'),
    meta: { title: '讨论区' },
  },
  {
    path: ':id',
    name: 'discussion-detail',
    component: () => import('./pages/DiscussionDetailPage.vue'),
    meta: { title: '文章详情' },
  },
]
