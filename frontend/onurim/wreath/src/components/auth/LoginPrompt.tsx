'use client'

import { useState } from 'react'
import { Coins, History, UserCheck } from 'lucide-react'
import { KakaoLoginButton } from '@/components/auth/KakaoLoginButton'
import { POINT_RATE } from '@/lib/points'
import type { Member } from '@/types/wreath'

const BENEFITS = [
  { icon: UserCheck, text: '보내는 분 성함·번호를 자동으로 채워요' },
  { icon: History, text: '이전 주문을 보고 같은 꽃집으로 다시 주문해요' },
  { icon: Coins, text: `주문금액의 ${POINT_RATE * 100}%를 포인트로 적립해요` },
]

export function LoginPrompt({ onLoggedIn }: { onLoggedIn: (member: Member) => void }) {
  const [dismissed, setDismissed] = useState(false)
  if (dismissed) return null

  return (
    <section className="rounded-2xl border border-gray-200 bg-white p-4 lg:p-5">
      <h2 className="text-sm font-bold lg:text-base">로그인하고 더 편하게 주문하세요</h2>
      <ul className="mt-3 space-y-1.5 text-sm text-gray-600">
        {BENEFITS.map(({ icon: Icon, text }) => (
          <li key={text} className="flex items-center gap-2">
            <Icon className="size-4 shrink-0 text-gray-400" aria-hidden />
            {text}
          </li>
        ))}
      </ul>
      <div className="mt-4 flex flex-col gap-2 lg:flex-row">
        <KakaoLoginButton onLoggedIn={onLoggedIn} className="lg:flex-1" />
        <button
          type="button"
          onClick={() => setDismissed(true)}
          className="rounded-xl border border-gray-200 px-4 py-3 text-sm font-medium text-gray-600 lg:flex-1"
        >
          비회원으로 주문
        </button>
      </div>
    </section>
  )
}
