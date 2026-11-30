'use client'

import { useState } from 'react'
import { useRouter } from 'next/navigation'
import Link from 'next/link'
import { MapPin, PencilLine } from 'lucide-react'
import { HomeHeader } from '@/components/Header'
import { PasteBox } from '@/components/PasteBox'
import { PreviousOrders } from '@/components/PreviousOrders'
import { readEvent } from '@/lib/api/wreathApi'
import { setDraft } from '@/lib/draft/draftStore'
import { emptyEvent } from '@/lib/event'

export default function HomePage() {
  const router = useRouter()
  const [text, setText] = useState('')
  const [imageName, setImageName] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)
  const [failed, setFailed] = useState(false)

  async function submit() {
    const input = text.trim()
    if ((!input && !imageName) || loading) return
    setLoading(true)
    setFailed(false)
    try {
      const { event } = await readEvent({ text: input, imageName })
      setDraft({ event, vendor: null, product: null, vendorChat: null })
      router.push('/chat')
    } catch {
      setFailed(true)
      setLoading(false)
    }
  }

  function startManual() {
    setDraft({ event: emptyEvent('MANUAL'), vendor: null, product: null, vendorChat: null })
    router.push('/confirm')
  }

  return (
    <>
      <HomeHeader />
      <main className="flex-1 px-5 pb-10 pt-6 lg:flex lg:flex-col lg:justify-center lg:pb-24">
        <h2 className="text-2xl font-bold leading-snug lg:text-center lg:text-3xl">
          어디로 화환을
          <br className="lg:hidden" />
          <span className="hidden lg:inline"> </span>
          보내세요?
        </h2>
        <p className="mb-6 mt-2 text-sm text-gray-500 lg:mb-8 lg:text-center lg:text-base">
          부고나 청첩장을 붙여넣거나 캡처를 올리면 읽어 드리고, 모자란 부분만 여쭤볼게요.
        </p>

        <PasteBox
          value={text}
          onChange={setText}
          imageName={imageName}
          onImageChange={setImageName}
          onSubmit={submit}
          loading={loading}
        />

        {failed && (
          <p role="alert" className="mt-4 text-sm text-red-600">
            읽는 중 문제가 생겼어요. 잠시 후 다시 시도하거나 아래 방법으로 직접 알려 주세요.
          </p>
        )}

        <PreviousOrders />

        <div className="mt-6 flex flex-wrap gap-2 lg:justify-center">
          <button
            type="button"
            onClick={startManual}
            className="flex items-center gap-2 rounded-full border border-gray-200 px-4 py-2 text-sm text-gray-700"
          >
            <PencilLine className="size-4 text-gray-500" aria-hidden />
            장소와 일시 직접 입력
          </button>
          <Link
            href="/region"
            className="flex items-center gap-2 rounded-full border border-gray-200 px-4 py-2 text-sm text-gray-700"
          >
            <MapPin className="size-4 text-gray-500" aria-hidden />
            지역으로 꽃집 찾기
          </Link>
        </div>
      </main>
    </>
  )
}
