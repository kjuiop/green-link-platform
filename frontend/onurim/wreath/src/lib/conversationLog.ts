// 고객 대화 기록(shop-api 저장, 기한 없이 보관). 고객 대응·규칙 개선용이며, 실패해도 화면에는 영향이 없다.
// 대화 ID 는 탭(sessionStorage)마다 하나, "새 주문"(resetDraft)에서 새로 만든다.
// 읽기·해석 요청은 서버가 직접 남기므로 여기서는 화면 메시지만 보낸다.
import { BRAND_SLUG } from '@/lib/brand'

const KEY = 'wreath.conversation.v1'
export const CONVERSATION_HEADER = 'X-Wreath-Conversation'

export type ConversationStage = 'EVENT' | 'VENDOR'

export interface LoggedMessage {
  role: 'ai' | 'user'
  text: string
}

export function conversationId(): string {
  let id = sessionStorage.getItem(KEY)
  if (!id) {
    id = crypto.randomUUID()
    sessionStorage.setItem(KEY, id)
  }
  return id
}

export function newConversation() {
  sessionStorage.setItem(KEY, crypto.randomUUID())
}

const MAX_BATCH = 20

export function logMessages(stage: ConversationStage, messages: LoggedMessage[]) {
  const items = messages
    .filter((m) => m.text.trim())
    .map((m) => ({ stage, role: m.role === 'user' ? 'CUSTOMER' : 'AI', text: m.text.slice(0, 2000) }))
  for (let i = 0; i < items.length; i += MAX_BATCH) {
    void fetch(`/api/shop/brands/${BRAND_SLUG}/conversations/${conversationId()}/messages`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ messages: items.slice(i, i + MAX_BATCH) }),
      keepalive: true,
    }).catch(() => {})
  }
}
