import { useSyncExternalStore } from 'react'
import { createSessionStore } from '@/lib/sessionStore'
import type { Member } from '@/types/wreath'

export const authStore = createSessionStore<Member | null>('wreath.auth.v1', null)

export function useMember(): Member | null {
  return useSyncExternalStore(authStore.subscribe, authStore.getSnapshot, authStore.getServerSnapshot)
}

/** 화면 상태를 비우고 회원 쿠키를 지운다(서버에 세션 없음) */
export function logout() {
  authStore.reset()
  fetch('/api/auth/logout', { method: 'POST' }).catch(() => {})
}

export function updateMember(patch: Partial<Member>) {
  const current = authStore.getSnapshot()
  if (current) authStore.set({ ...current, ...patch })
}
