'use client'

import { useEffect } from 'react'
import { fetchMe } from '@/lib/api/wreathApi'
import { authStore } from '@/lib/auth/authStore'
import { MOCK_MEMBER } from '@/mocks/member'

/**
 * 처음 열 때 회원 쿠키로 내 정보를 받아 화면 상태를 맞춘다(새로고침·다른 탭 로그아웃·토큰 만료 반영).
 * 카카오 간편로그인은 아직 Mock(서버 쿠키 없음)이라 Mock 회원은 그대로 둔다.
 */
export function MemberSync() {
  useEffect(() => {
    fetchMe()
      .then((member) => {
        if (member) {
          authStore.set({ ...member, ribbonLeft: authStore.getSnapshot()?.ribbonLeft ?? '' })
          return
        }
        const current = authStore.getSnapshot()
        if (current && current.id !== MOCK_MEMBER.id) authStore.reset()
      })
      .catch(() => {})
  }, [])
  return null
}
