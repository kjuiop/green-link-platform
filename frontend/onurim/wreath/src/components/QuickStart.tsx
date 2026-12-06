'use client'

import { useRouter } from 'next/navigation'
import { logMessages } from '@/lib/conversationLog'
import { setDraft } from '@/lib/draft/draftStore'
import { emptyEvent } from '@/lib/event'
import type { EventKind } from '@/types/wreath'

const STARTS: { label: string; kind: EventKind }[] = [
  { label: '🕯️ 장례식장에 근조화환 보내기', kind: 'FUNERAL' },
  { label: '💐 결혼식에 축하화환 보내기', kind: 'WEDDING' },
  { label: '🎉 개업·승진 축하화환 보내기', kind: 'OTHER' },
]

const chip = 'rounded-full border border-brand-200 bg-brand-50 px-3.5 py-2 text-sm font-medium text-brand-700 disabled:opacity-50'

/** 부고·청첩 문구 없이도 바로 시작하는 '자주 쓰는 말'. 문장을 읽기 API 로 보내지 않고 흐름을 바로 연다. */
export function QuickStart({ disabled }: { disabled?: boolean }) {
  const router = useRouter()

  function start(label: string, kind: EventKind) {
    logMessages('HOME', [{ role: 'user', text: `[버튼] ${label}` }])
    setDraft({ event: { ...emptyEvent('MANUAL'), kind, kindPreset: true }, vendor: null, product: null, vendorChat: null })
    router.push('/chat')
  }

  return (
    <div className="mt-4">
      <p className="mb-2 text-xs text-gray-500 lg:text-center">이렇게 시작할 수도 있어요</p>
      <div className="flex flex-wrap gap-2 lg:justify-center">
        {STARTS.map(({ label, kind }) => (
          <button key={kind} type="button" disabled={disabled} onClick={() => start(label, kind)} className={chip}>
            {label}
          </button>
        ))}
        <button
          type="button"
          disabled={disabled}
          onClick={() => {
            logMessages('HOME', [{ role: 'user', text: '[버튼] 주문한 화환 확인' }])
            router.push('/ask')
          }}
          className={chip}
        >
          📦 주문한 화환 확인
        </button>
      </div>
    </div>
  )
}
