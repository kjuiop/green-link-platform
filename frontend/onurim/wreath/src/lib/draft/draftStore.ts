import { useSyncExternalStore } from 'react'
import { createSessionStore } from '@/lib/sessionStore'
import { newConversation } from '@/lib/conversationLog'
import type { EventInfo, Order, Product, SenderInfo, VendorChat, VendorSummary } from '@/types/wreath'

export interface Draft {
  event: EventInfo | null
  vendor: VendorSummary | null
  product: Product | null
  vendorChat?: VendorChat | null
  reorder?: boolean
  sender?: SenderInfo | null
  /** 개인정보 안내 [확인했어요] 시각(ISO). 새 주문이면 비워져 다시 안내한다 */
  noticeAckAt?: string | null
}

const EMPTY_DRAFT: Draft = { event: null, vendor: null, product: null }
const EMPTY_ORDERS: Order[] = []

export const draftStore = createSessionStore<Draft>('wreath.draft.v2', EMPTY_DRAFT)
export const orderStore = createSessionStore<Order[]>('wreath.orders.v1', EMPTY_ORDERS)

export function useDraft(): Draft {
  return useSyncExternalStore(draftStore.subscribe, draftStore.getSnapshot, draftStore.getServerSnapshot)
}

export function useOrders(): Order[] {
  return useSyncExternalStore(orderStore.subscribe, orderStore.getSnapshot, orderStore.getServerSnapshot)
}

const subscribeNothing = () => () => {}

export function useHydrated(): boolean {
  return useSyncExternalStore(subscribeNothing, () => true, () => false)
}

export function setDraft(next: Draft) {
  draftStore.set(next)
}

export function patchDraft(patch: Partial<Draft>) {
  draftStore.set({ ...draftStore.getSnapshot(), ...patch })
}

export function resetDraft() {
  draftStore.reset()
  newConversation()
}
