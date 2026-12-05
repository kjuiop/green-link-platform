import type { Conversation, ConversationPage } from '@/types/conversation'
import { apiFetch } from './client'

/** 고객 관리 안의 상담 기록 — 그 고객 주문과 연결된 대화만 */
const base = (brandId: number, customerId: number) => `/api/brands/${brandId}/customers/${customerId}/conversations`

export function fetchCustomerConversations(
  brandId: number,
  customerId: number,
  page: number,
  size: number,
): Promise<ConversationPage> {
  return apiFetch<ConversationPage>(`${base(brandId, customerId)}?page=${page}&size=${size}`)
}

export function fetchCustomerConversation(
  brandId: number,
  customerId: number,
  conversationId: string,
): Promise<Conversation> {
  return apiFetch<Conversation>(`${base(brandId, customerId)}/${conversationId}`)
}
