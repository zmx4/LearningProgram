import type { RouteRecordRaw } from 'vue-router'

export {
  fetchCourseOverview,
  fetchPublicCourseOverview,
  fetchCourseOptions,
  fetchCourseDetail,
  fetchCourseProgress,
  recordCourseStudy,
  fetchAdminCourses,
  fetchAdminCourse,
  createCourse,
  updateCourse,
  deleteCourse,
  summarizeCourseChapter,
} from './api'
export type {
  CourseStatus,
  CourseProgress,
  CourseProgressSummary,
  CourseOverview,
  CourseChapter,
  CourseQuestionSet,
  CourseDetail,
  CourseStudyProgress,
  CourseStudyResult,
  CourseOption,
  CourseChapterDraft,
  AdminCourse,
  CourseSavePayload,
} from './types'

export const courseRoutes: RouteRecordRaw[] = [
  {
    path: '',
    name: 'courses',
    component: () => import('./pages/CoursesPage.vue'),
    meta: { title: '我的课程' },
  },
  {
    path: ':id',
    name: 'course-study',
    component: () => import('./pages/CourseStudyPage.vue'),
    meta: { title: '课程学习' },
  },
]

export const adminCourseRoute: RouteRecordRaw = {
  path: 'courses',
  name: 'admin-courses',
  component: () => import('./pages/AdminCourses.vue'),
  meta: { title: '课程管理' },
}
