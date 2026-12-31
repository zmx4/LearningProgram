import type { RouteRecordRaw } from 'vue-router'

export { fetchQuestionSets, fetchDailyWord } from './api'
export type { QuestionSet, Word } from './types'

export const assessmentRoutes: RouteRecordRaw[] = [
  {
    path: '',
    name: 'tests',
    component: () => import('./pages/TestsPage.vue'),
    meta: { title: '测试中心' },
  },
  {
    path: 'words',
    name: 'tests-words',
    component: () => import('./pages/WordTestPage.vue'),
    meta: { title: '单词测试' },
  },
  {
    path: 'knowledge',
    name: 'tests-knowledge',
    component: () => import('./pages/KnowledgeTestPage.vue'),
    meta: { title: '知识测试' },
  },
]

export const adminAssessmentRoutes: RouteRecordRaw[] = [
  {
    path: 'questions',
    name: 'admin-questions',
    component: () => import('./pages/AdminQuestions.vue'),
    meta: { title: '题目管理' },
  },
  {
    path: 'sets',
    name: 'admin-sets',
    component: () => import('./pages/AdminQuestionSets.vue'),
    meta: { title: '题集管理' },
  },
]
