'use client'

import { useState } from 'react'
import { useRouter } from 'next/navigation'
import Link from 'next/link'
import { MapPin, PencilLine, TriangleAlert } from 'lucide-react'
import { HomeHeader } from '@/components/Header'
import { PasteBox } from '@/components/PasteBox'
import { parseEventText } from '@/lib/api/wreathApi'
import { setDraft } from '@/lib/draft/draftStore'
import { emptyEvent } from '@/lib/event'

type Status = 'idle' | 'loading' | 'failed'

export default function HomePage() {
  const router = useRouter()
  const [text, setText] = useState('')
  const [status, setStatus] = useState<Status>('idle')

  async function submit() {
    const input = text.trim()
    if (!input || status === 'loading') return
    setStatus('loading')
    try {
      const event = await parseEventText(input)
      setDraft({ event, vendor: null, product: null })
      router.push('/confirm')
    } catch {
      setStatus('failed')
    }
  }

  function startManual() {
    setDraft({ event: emptyEvent('MANUAL'), vendor: null, product: null })
    router.push('/confirm')
  }

  return (
    <>
      <HomeHeader />
      <main className="flex-1 px-5 pb-10 pt-6">
        <h2 className="text-2xl font-bold leading-snug">
          어디로 화환을
          <br />
          보내세요?
        </h2>
        <p className="mb-6 mt-2 text-sm text-gray-500">
          부고나 청첩장을 그대로 붙여넣으면 장소를 찾아 근처 꽃집을 보여드려요.
        </p>

        <PasteBox
          value={text}
          onChange={(value) => {
            setText(value)
            if (status === 'failed') setStatus('idle')
          }}
          onSubmit={submit}
          loading={status === 'loading'}
        />

        {status === 'failed' && (
          <div role="alert" className="mt-4 rounded-2xl border border-amber-200 bg-amber-50 p-4">
            <p className="flex items-center gap-2 text-sm font-semibold text-amber-800">
              <TriangleAlert className="size-4" aria-hidden />
              내용을 읽지 못했어요
            </p>
            <p className="mt-1 text-sm text-amber-700">
              아래 방법으로 장소를 직접 알려 주세요. 다른 내용을 다시 붙여넣어도 돼요.
            </p>
          </div>
        )}

        <div className="mt-6 space-y-3">
          <button
            type="button"
            onClick={startManual}
            className="flex w-full items-center gap-3 rounded-2xl border border-gray-200 px-4 py-4 text-left"
          >
            <PencilLine className="size-5 text-brand-600" aria-hidden />
            <span>
              <span className="block text-sm font-semibold">장소와 일시 직접 입력</span>
              <span className="block text-xs text-gray-500">장례식장·예식장 정보를 직접 적어요</span>
            </span>
          </button>
          <Link
            href="/region"
            className="flex w-full items-center gap-3 rounded-2xl border border-gray-200 px-4 py-4 text-left"
          >
            <MapPin className="size-5 text-brand-600" aria-hidden />
            <span>
              <span className="block text-sm font-semibold">지역으로 꽃집 찾기</span>
              <span className="block text-xs text-gray-500">시/도, 시/군/구를 골라 꽃집을 바로 봐요</span>
            </span>
          </Link>
        </div>
      </main>
    </>
  )
}
