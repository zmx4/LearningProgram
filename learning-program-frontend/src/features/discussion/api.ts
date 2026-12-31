import { del, get, post } from '@/net'
import type { DiscussionComment, DiscussionPostDetail, DiscussionPostPage, DiscussionPostSummary } from './types'

type Failure = (message: string, status?: number) => void

const base = '/api/discussions'

export function fetchDiscussionPosts(page: number, size: number,
                                    success: (data: DiscussionPostPage) => void, failure?: Failure) {
  get<DiscussionPostPage>(`${base}?page=${page}&size=${size}`, success, failure)
}

export function createDiscussionPost(title: string, content: string,
                                     success: (data: DiscussionPostSummary) => void, failure?: Failure) {
  post<DiscussionPostSummary>(base, { title, content }, success, failure)
}

export function fetchDiscussionPost(postId: number, success: (data: DiscussionPostDetail) => void, failure?: Failure) {
  get<DiscussionPostDetail>(`${base}/${postId}`, success, failure)
}

export function fetchDiscussionComments(postId: number, success: (data: DiscussionComment[]) => void,
                                        failure?: Failure) {
  get<DiscussionComment[]>(`${base}/${postId}/comments`, success, failure)
}

export function createDiscussionComment(postId: number, content: string,
                                        success: (data: DiscussionComment) => void, failure?: Failure) {
  post<DiscussionComment>(`${base}/${postId}/comments`, { content }, success, failure)
}

export function deleteDiscussionPost(postId: number, success: () => void, failure?: Failure) {
  del<void>(`${base}/${postId}`, null, success, failure)
}

export function deleteDiscussionComment(postId: number, commentId: number, success: () => void, failure?: Failure) {
  del<void>(`${base}/${postId}/comments/${commentId}`, null, success, failure)
}
