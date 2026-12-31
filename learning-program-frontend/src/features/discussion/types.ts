export interface DiscussionPostSummary {
  id: number
  title: string
  summary: string
  authorId: number
  authorName: string
  commentCount: number
  createdAt: string
}

export interface DiscussionPostPage {
  items: DiscussionPostSummary[]
  total: number
  page: number
  size: number
}

export interface DiscussionPostDetail {
  id: number
  title: string
  content: string
  authorId: number
  authorName: string
  commentCount: number
  createdAt: string
}

export interface DiscussionComment {
  id: number
  postId: number
  authorId: number
  authorName: string
  content: string
  createdAt: string
}
