import { del, get, post, put, publicGet } from '@/net'
import type {
  AdminCourse,
  CourseDetail,
  CourseOption,
  CourseOverview,
  CourseSavePayload,
  CourseStudyProgress,
  CourseStudyResult,
  CourseProgress,
} from './types'

type Failure = (message: string, status?: number) => void
type ErrorCallback = (error: unknown) => void

const base = '/api/courses'
const adminBase = '/api/admin/courses'

/** 登录用户的学习总览（我的课程 + 统计）。 */
export function fetchCourseOverview(success: (data: CourseOverview) => void, failure?: Failure) {
  get<CourseOverview>(`${base}/progress`, success, failure)
}

/** 游客首页展示课程列表：不带登录态请求，失败时静默。 */
export function fetchPublicCourseOverview(success: (courses: CourseProgress[]) => void) {
  publicGet<CourseOverview>(`${base}/progress`, data => success(data.courses ?? []), () => undefined)
}

/** 小组任务发布时加载课程选项，静默失败。 */
export function fetchCourseOptions(success: (options: CourseOption[]) => void) {
  get<CourseOverview>(`${base}/progress`, data => {
    success((data.courses ?? []).map(course => ({ id: course.courseId, title: course.title })))
  }, () => undefined)
}

export function fetchCourseDetail(courseId: number, success: (data: CourseDetail) => void, failure?: Failure) {
  get<CourseDetail>(`${base}/${courseId}`, success, failure)
}

export function fetchCourseProgress(courseId: number, success: (data: CourseStudyProgress) => void, failure?: Failure) {
  get<CourseStudyProgress>(`${base}/${courseId}/progress`, success, failure)
}

/** 上报一次章节学习记录，返回课程最新进度与本轮奖励。 */
export function recordCourseStudy(courseId: number, chapterId: number, durationSeconds: number,
                                  success: (data: CourseStudyResult) => void, failure?: Failure) {
  post<CourseStudyResult>(`${base}/${courseId}/progress`, { chapterId, durationSeconds }, success, failure)
}

export function fetchAdminCourses(success: (data: AdminCourse[]) => void, failure?: Failure) {
  get<AdminCourse[]>(adminBase, success, failure)
}

export function fetchAdminCourse(courseId: number, success: (data: AdminCourse) => void) {
  get<AdminCourse>(`${adminBase}/${courseId}`, success)
}

export function createCourse(payload: CourseSavePayload, success: (data: AdminCourse) => void, failure?: Failure) {
  post<AdminCourse>(adminBase, payload, success, failure)
}

export function updateCourse(courseId: number, payload: CourseSavePayload, success: (data: AdminCourse) => void,
                            failure?: Failure) {
  put<AdminCourse>(`${adminBase}/${courseId}`, payload, success, failure)
}

export function deleteCourse(courseId: number, success: () => void, failure?: Failure) {
  del<void>(`${adminBase}/${courseId}`, null, success, failure)
}

/** 管理端课程编辑：调用 AI 生成单章摘要草稿。 */
export function summarizeCourseChapter(title: string, content: string,
                                       success: (data: { summary: string }) => void,
                                       failure?: Failure, error?: ErrorCallback) {
  post<{ summary: string }>('/api/admin/ai/courses/chapter-summary', { title, content }, success, failure, error)
}
