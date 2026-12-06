'use client'

import { useEffect } from 'react'
import { fetchMe } from '@/lib/api/wreathApi'
import { authStore } from '@/lib/auth/authStore'

/**
 * 처음 열 때 회원 쿠키로 내 정보를 받아 화면 상태를 맞춘다(카카오 로그인 후 돌아옴·새로고침·토큰 만료 반영).
 */
export function MemberSync() {
  useEffect(() => {
    fetchMe()
      .then((member) => {
        if (member) {
          authStore.set({ ...member, ribbonLeft: authStore.getSnapshot()?.ribbonLeft ?? '' })
          return
        }
        if (authStore.getSnapshot()) authStore.reset()
      })
      .catch(() => {})
  }, [])
  return null
}
