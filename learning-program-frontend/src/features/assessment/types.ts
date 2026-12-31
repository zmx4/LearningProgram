export type Source = 'cet4' | 'cet6'
export type QuestionKind = 'single' | 'multiple' | 'blank'

export interface TestType {
  id: number
  code: string
  name: string
  description: string | null
  createdAt: string
}

export interface QuestionOption {
  key: string
  text: string
}

export interface TestQuestion {
  id: number
  typeId: number
  kind: QuestionKind
  content: QuestionContent
  createdAt: string
}

export interface QuestionContent {
  stem: string
  options: QuestionOption[]
  answer: string[]
  analysis?: string | null
}

export interface AiQuestionDraft {
  kind: QuestionKind
  content: QuestionContent
}

export interface QuestionSet {
  id: number
  title: string
  description: string | null
  questionCount: number
  createdAt: string
}

export interface QuestionSetDetail extends Omit<QuestionSet, 'questionCount'> {
  questions: TestQuestion[]
}

export interface Word {
  id: number
  word: string
  translation: string | null
}

export interface AnswerDetail {
  questionId: number
  kind: QuestionKind
  userAnswer: string[]
  correct: boolean
}

export interface TestResult {
  totalCount: number
  correctCount: number
  durationSeconds: number
}

export interface WordResult extends TestResult {
  source: Source
}

export interface KnowledgeResult extends TestResult {
  typeId?: number | null
  setId?: number
  detail: AnswerDetail[]
}

export interface TestRecord extends TestResult {
  id: number
  wrongCount: number
  score: number
  createdAt: string
}

export interface WordRecord extends TestRecord {
  source: Source
}

export interface KnowledgeRecord extends TestRecord {
  typeId: number | null
  typeName: string
  detail: AnswerDetail[] | null
}

export interface TestHistory<T extends TestRecord> {
  summary: {
    testCount: number
    averageScore: number
    bestScore: number
    totalQuestions: number
    totalCorrect: number
  }
  records: T[]
}
