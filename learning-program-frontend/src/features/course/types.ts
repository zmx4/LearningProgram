export type CourseStatus = 'not_started' | 'in_progress' | 'completed'

export interface CourseProgress {
  courseId: number
  title: string
  description: string | null
  icon: string | null
  chapterCount: number
  studiedCount: number
  status: CourseStatus
  totalSeconds: number
  lastStudiedAt: string | null
  completedAt: string | null
}

export interface CourseProgressSummary {
  ongoingCount: number
  completedCount: number
  weeklySeconds: number
}

export interface CourseOverview {
  summary: CourseProgressSummary
  courses: CourseProgress[]
}

export interface CourseChapter {
  id: number
  title: string
  content: string | null
}

export interface CourseQuestionSet {
  id: number
  title: string
  description: string | null
  questionCount: number
}

export interface CourseDetail {
  id: number
  title: string
  description: string | null
  icon: string | null
  rewardPoints: number | null
  questionSets: CourseQuestionSet[] | null
  chapters: CourseChapter[]
}

export interface CourseStudyProgress {
  courseId: number
  chapterCount: number
  studiedCount: number
  status: CourseStatus
  studiedChapterIds: number[]
}

export interface CourseStudyResult {
  studiedCount: number
  totalCount: number
  status: string
  awardedPoints: number | null
}

/** 小组任务绑定课程时使用的精简选项。 */
export interface CourseOption {
  id: number
  title: string
}

export interface CourseChapterDraft {
  id: number | null
  title: string
  content: string
}

export interface AdminCourse {
  id: number
  title: string
  description: string | null
  icon: string | null
  sortOrder: number
  rewardPoints: number
  createdAt: string
  chapterCount: number
  questionSetIds: number[] | null
  chapters: CourseChapterDraft[] | null
}

export interface CourseSavePayload {
  title: string
  description: string
  icon: string
  sortOrder: number
  rewardPoints: number
  questionSetIds: number[]
  chapters: (CourseChapterDraft & { sortOrder: number })[]
}
