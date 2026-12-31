import { del, get, post, publicGet, put } from '@/net'
import type {
  AiQuestionDraft, KnowledgeRecord, KnowledgeResult, QuestionContent, QuestionSet, QuestionSetDetail,
  Source, TestHistory, TestQuestion, TestType, Word, WordRecord, WordResult,
} from './types'

type Failure = (message: string, status?: number) => void

export function fetchDailyWord(source: Source, success: (words: Word[]) => void, failure?: Failure) {
  publicGet<Word[]>(`/api/dictionary/${source}?count=1`, success, failure)
}

export function fetchTestWords(source: Source, success: (words: Word[]) => void, failure?: Failure) {
  get<Word[]>(`/api/dictionary/${source}?count=10`, success, failure)
}

export function fetchWordHistory(success: (history: TestHistory<WordRecord>) => void) {
  get<TestHistory<WordRecord>>('/api/tests/words/history', success)
}

export function submitWordResult(payload: WordResult, success: (data: WordRecord) => void) {
  post<WordRecord>('/api/tests/words/results', payload, success)
}

export function fetchKnowledgeHistory(success: (history: TestHistory<KnowledgeRecord>) => void) {
  get<TestHistory<KnowledgeRecord>>('/api/tests/knowledge/history', success)
}

export function submitKnowledgeResult(payload: KnowledgeResult, success: (data: KnowledgeRecord) => void,
                                      failure?: Failure) {
  post<KnowledgeRecord>('/api/tests/knowledge/results', payload, success, failure)
}

export function fetchQuestionSets(success: (sets: QuestionSet[]) => void, failure?: Failure) {
  get<QuestionSet[]>('/api/question-sets', success, failure)
}

export function fetchQuestionSet(id: number, success: (data: QuestionSetDetail) => void, failure?: Failure) {
  get<QuestionSetDetail>(`/api/question-sets/${id}`, success, failure)
}

export function fetchTestTypes(success: (types: TestType[]) => void, failure?: Failure) {
  get<TestType[]>('/api/test-types', success, failure)
}

export function fetchQuestions(typeId: number, count: number | null,
                               success: (questions: TestQuestion[]) => void, failure?: Failure) {
  const query = count === null ? '' : `&count=${count}`
  get<TestQuestion[]>(`/api/test-questions?typeId=${typeId}${query}`, success, failure)
}

export function generateQuestionDrafts(payload: { kind: string; material: string; count: number },
                                       success: (data: AiQuestionDraft[]) => void, failure: Failure,
                                       error: (error: unknown) => void) {
  post<AiQuestionDraft[]>('/api/admin/ai/questions/generate', payload, success, failure, error)
}

export function saveQuestion(id: number | null, payload: { typeId: number; kind: string; content: QuestionContent },
                         success: () => void, failure: Failure) {
  if (id === null) post('/api/admin/test-questions', payload, success, failure)
  else put(`/api/admin/test-questions/${id}`, payload, success, failure)
}

export function deleteQuestion(id: number, success: () => void) {
  del(`/api/admin/test-questions/${id}`, null, success)
}

export function saveTestType(id: number | null, payload: { code: string; name: string; description: string },
                         success: () => void, failure: Failure) {
  if (id === null) post('/api/admin/test-types', payload, success, failure)
  else put(`/api/admin/test-types/${id}`, payload, success, failure)
}

export function deleteTestType(id: number, success: () => void) {
  del(`/api/admin/test-types/${id}`, null, success)
}

export function saveQuestionSet(id: number | null, payload: { title: string; description: string; questionIds: number[] },
                         success: () => void, failure: Failure) {
  if (id === null) post('/api/admin/question-sets', payload, success, failure)
  else put(`/api/admin/question-sets/${id}`, payload, success, failure)
}

export function deleteQuestionSet(id: number, success: () => void) {
  del(`/api/admin/question-sets/${id}`, null, success)
}
