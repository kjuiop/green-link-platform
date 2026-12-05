import type { Conversation, ConversationPage } from '@/types/conversation'
import { apiFetch } from './client'

const base = (brandId: number) => `/api/brands/${brandId}/conversations`

export interface ConversationQuery {
  keyword: string
  customerId: number | null
  problemsOnly: boolean
  page: number
  size: number
}

export function fetchConversations(brandId: number, q: ConversationQuery): Promise<ConversationPage> {
  const params = new URLSearchParams({ page: String(q.page), size: String(q.size) })
  if (q.keyword.trim()) params.set('keyword', q.keyword.trim())
  if (q.customerId !== null) params.set('customerId', String(q.customerId))
  if (q.problemsOnly) params.set('problemsOnly', 'true')
  return apiFetch<ConversationPage>(`${base(brandId)}?${params}`)
}

export function fetchConversation(brandId: number, conversationId: string): Promise<Conversation> {
  return apiFetch<Conversation>(`${base(brandId)}/${conversationId}`)
}
