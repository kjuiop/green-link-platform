'use client'

import { useState } from 'react'
import { useRouter } from 'next/navigation'
import Link from 'next/link'
import { MapPin, PencilLine } from 'lucide-react'
import { HomeHeader } from '@/components/Header'
import { PasteBox } from '@/components/PasteBox'
import { PreviousOrders } from '@/components/PreviousOrders'
import { ApiError, readEvent } from '@/lib/api/wreathApi'
import { setDraft } from '@/lib/draft/draftStore'
import { emptyEvent } from '@/lib/event'
import { handOffInquiry, isClearOrderInquiry, mayBeOrderInquiry } from '@/lib/orderInquiry'

const IMAGE_ONLY_MESSAGE = '캡처 이미지는 아직 읽을 수 없어요. 부고·청첩 문구나 링크를 붙여넣거나 아래 방법으로 직접 알려 주세요.'
const LINK_UNREADABLE_MESSAGE = '링크를 읽지 못했어요. 부고·청첩 문구를 붙여넣거나 아래 방법으로 직접 알려 주세요.'
const NOT_EVENT_MESSAGE = '부고·청첩 내용을 찾지 못했어요. 부고·청첩 문구나 링크를 붙여넣거나 아래 방법으로 직접 알려 주세요.'
const RATE_LIMITED_MESSAGE = '요청이 많아 잠시 쉬고 있어요. 잠시 후 다시 시도하거나 아래 방법으로 직접 알려 주세요.'
const FAILED_MESSAGE = '읽는 중 문제가 생겼어요. 잠시 후 다시 시도하거나 아래 방법으로 직접 알려 주세요.'

export default function HomePage() {
  const router = useRouter()
  const [text, setText] = useState('')
  const [imageName, setImageName] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function submit() {
    const input = text.trim()
    if ((!input && !imageName) || loading) return
    if (!input) {
      setError(IMAGE_ONLY_MESSAGE)
      return
    }
    // 주문 문의("화환 언제 와요?", 주문번호)는 부고 읽기 없이 문의 대화로
    if (isClearOrderInquiry(input)) {
      askOrder(input)
      return
    }
    setLoading(true)
    setError(null)
    try {
      const { event, failureReason } = await readEvent({ text: input, imageName })
      if (failureReason === 'NOT_EVENT' && mayBeOrderInquiry(input)) {
        askOrder(input)
        return
      }
      if (failureReason) {
        setError(failureReason === 'NOT_EVENT' ? NOT_EVENT_MESSAGE : LINK_UNREADABLE_MESSAGE)
        setLoading(false)
        return
      }
      setDraft({ event, vendor: null, product: null, vendorChat: null })
      router.push('/chat')
    } catch (e) {
      setError(e instanceof ApiError && e.code === 'SHOP_AI_002' ? RATE_LIMITED_MESSAGE : FAILED_MESSAGE)
      setLoading(false)
    }
  }

  function askOrder(input: string) {
    handOffInquiry(input)
    router.push('/ask')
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
          부고나 청첩장의 링크·문구를 붙여넣으면 읽어 드리고, 모자란 부분만 여쭤볼게요.
        </p>

        <PasteBox
          value={text}
          onChange={setText}
          imageName={imageName}
          onImageChange={setImageName}
          onSubmit={submit}
          loading={loading}
        />

        <p className="mt-3 text-xs text-gray-400 lg:text-center">
          주문한 화환이 궁금하면 &quot;주문 어떻게 됐어?&quot;라고 물어보세요.
        </p>

        {error && (
          <p role="alert" className="mt-4 text-sm text-red-600">
            {error}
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
