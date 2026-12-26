'use client'

import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useRouter } from 'next/navigation'
import { SearchX, SendHorizontal } from 'lucide-react'
import { StepHeader } from '@/components/Header'
import { DraftGate, type ReadyDraft } from '@/components/DraftGate'
import { ChatBubble } from '@/components/chat/ChatBubble'
import { ConditionBar } from '@/components/vendor/ConditionBar'
import { RecommendationBubble } from '@/components/vendor/RecommendationBubble'
import { SuggestionChips } from '@/components/vendor/SuggestionChips'
import { ThinkingBubble } from '@/components/vendor/ThinkingBubble'
import { interpretPreference, listVendors } from '@/lib/api/wreathApi'
import { defaultCategory } from '@/lib/categories'
import { draftStore, patchDraft, useDraft } from '@/lib/draft/draftStore'
import { formatPrice } from '@/lib/format'
import { applyIntent } from '@/lib/preferenceParser'
import { logMessages } from '@/lib/conversationLog'
import {
  GUIDE_TEXT,
  NO_ALTERNATIVE_TEXT,
  NO_MORE_TEXT,
  NO_RECOMMENDATION_TEXT,
  anyStats,
  copula,
  euro,
  findChosenVendor,
  emptyText,
  notFoundText,
  pickCheapestProduct,
  recapLine,
  recommend,
  suggestionChips,
} from '@/lib/vendorRecommend'
import type { EventInfo, Preference, Product, Vendor, VendorChat, VendorChatMessage } from '@/types/wreath'

interface Loaded {
  key: string
  vendors: Vendor[] | null
}

const regionKey = (event: EventInfo) => `${event.sido}/${event.sigungu}`

function nextId(messages: VendorChatMessage[]): string {
  return `m${messages.length}`
}

function aiMessage(
  messages: VendorChatMessage[],
  args: { vendors: Vendor[]; preference: Preference; event: EventInfo; now: number },
  lead: (summary: string) => string,
  emptyLead = '',
): VendorChatMessage {
  const rec = recommend(args)
  const id = nextId(messages)
  // 추천할 곳이 없으면 "골라봤어요" 같은 앞말 없이 이유와 대안부터
  if (!rec.top) {
    return { id, role: 'ai', text: `${emptyLead}${emptyText(args.vendors, args.preference, args.event.sigungu)}` }
  }
  return {
    id,
    role: 'ai',
    text: `${lead(rec.summary)} 제가 고른 곳은 ${rec.top.name}${copula(rec.top.name)}.`,
    lines: rec.lines,
    notes: rec.notes,
    topId: rec.top.id,
    alternatives: rec.alternatives.map(({ vendorId, tag, line }) => ({ vendorId, tag, line })),
  }
}

function VendorChatView({ draft }: { draft: ReadyDraft }) {
  const router = useRouter()
  const { event, vendor: selectedVendor, product: selectedProduct } = draft
  const chat = useDraft().vendorChat ?? null
  const key = regionKey(event)
  const [loaded, setLoaded] = useState<Loaded | null>(null)
  const [busy, setBusy] = useState(false)
  const [input, setInput] = useState('')
  const [now] = useState(() => Date.now())
  const bottomRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    let cancelled = false
    listVendors(event.sido, event.sigungu)
      .then((vendors) => {
        if (!cancelled) setLoaded({ key, vendors })
      })
      .catch(() => {
        if (!cancelled) setLoaded({ key, vendors: null })
      })
    return () => {
      cancelled = true
    }
  }, [event.sido, event.sigungu, key])

  const loading = loaded?.key !== key
  const vendors = loading ? null : loaded.vendors

  useEffect(() => {
    if (!vendors || draftStore.getSnapshot().vendorChat) return
    const preference: Preference = { priorities: [], budget: null, category: defaultCategory(event.kind) }
    const first =
      vendors.length === 0
        ? ({
            id: 'm0',
            role: 'ai',
            text: `${recapLine(event)} 아쉽게도 ${event.sigungu}에는 주문을 받는 꽃집이 아직 없어요. 다른 지역으로 바꿔 말씀해 주세요.`,
          } satisfies VendorChatMessage)
        : aiMessage(
            [],
            { vendors, preference, event, now },
            () => `${recapLine(event)} 그 조건에 맞는 꽃집을 골라봤어요.`,
            `${recapLine(event)} `,
          )
    patchDraft({ vendorChat: { preference, messages: [first] } })
  }, [vendors, event, now])

  const messageCount = chat?.messages.length ?? 0
  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' })
  }, [messageCount, busy])

  // 대화 기록: 저장된 대화(sessionStorage)를 다시 열면 이미 보낸 것으로 보고, 새로 붙은 메시지만 보낸다
  const loggedRef = useRef(messageCount)
  useEffect(() => {
    const messages = chat?.messages ?? []
    if (messages.length <= loggedRef.current) return
    logMessages('VENDOR', messages.slice(loggedRef.current).map(toLogged))
    loggedRef.current = messages.length
  }, [chat])

  function select(vendor: Vendor, product: Product) {
    patchDraft({ vendor: { id: vendor.id, name: vendor.name, phone: vendor.phone }, product })
  }

  function save(next: VendorChat) {
    patchDraft({ vendorChat: next })
  }

  async function send(text: string) {
    const trimmed = text.trim()
    const current = draftStore.getSnapshot().vendorChat
    if (!trimmed || busy || !current || !vendors) return
    setBusy(true)
    setInput('')
    const withUser: VendorChat = {
      ...current,
      messages: [...current.messages, { id: nextId(current.messages), role: 'user', text: trimmed }],
    }
    save(withUser)

    const replyText = (body: string) =>
      save({ ...withUser, messages: [...withUser.messages, { id: nextId(withUser.messages), role: 'ai', text: body }] })

    try {
      const intent = await interpretPreference(trimmed)
      if (intent.unrecognized) {
        replyText(GUIDE_TEXT)
        return
      }

      const lastRecommendation = withUser.messages.findLast((m) => m.topId)

      if (intent.choose) {
        if (!lastRecommendation) return replyText(NO_RECOMMENDATION_TEXT)
        const chosen = findChosenVendor(lastRecommendation, intent.choose, vendors)
        if (!chosen) return replyText(NO_ALTERNATIVE_TEXT)
        const product = pickCheapestProduct(chosen, withUser.preference.category)
        if (!product) return replyText(notFoundText(withUser.preference))
        select(chosen, product)
        return replyText(`${chosen.name} ${product.name}(${formatPrice(product.price)}) 상품으로 담았어요. 아래 "주문서 작성"을 눌러 주세요.`)
      }

      if (intent.next && !lastRecommendation) return replyText(NO_RECOMMENDATION_TEXT)

      const preference = applyIntent(withUser.preference, intent, defaultCategory(event.kind), lastRecommendation?.topId)
      if (intent.next && !recommend({ vendors, preference, event, now }).top) return replyText(NO_MORE_TEXT)
      let activeEvent = event
      let list = vendors
      let regionLead = ''
      if (intent.region && (intent.region.sido !== event.sido || intent.region.sigungu !== event.sigungu)) {
        activeEvent = { ...event, ...intent.region }
        list = await listVendors(intent.region.sido, intent.region.sigungu)
        setLoaded({ key: regionKey(activeEvent), vendors: list })
        patchDraft({ event: activeEvent, vendor: null, product: null })
        regionLead = `${activeEvent.sigungu}${euro(activeEvent.sigungu)} 바꿔서 다시 찾아봤어요. `
      }

      const reply =
        list.length === 0
          ? ({
              id: nextId(withUser.messages),
              role: 'ai',
              text: `${regionLead}${activeEvent.sigungu}에는 주문을 받는 꽃집이 아직 없어요. 다른 지역으로 바꿔 말씀해 주세요.`,
            } satisfies VendorChatMessage)
          : aiMessage(
              withUser.messages,
              { vendors: list, preference, event: activeEvent, now },
              (summary) =>
                `${regionLead}${intent.reset ? '조건을 처음 상태로 돌려서 다시 골랐어요.' : intent.next ? '이미 보여드린 곳은 빼고 다시 골랐어요.' : summary}`,
              regionLead,
            )
      save({ preference, messages: [...withUser.messages, reply] })
    } finally {
      setBusy(false)
    }
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    void send(input)
  }

  const canNext = !!selectedVendor && !!selectedProduct
  const preference = chat?.preference
  const lastRecommendationId = chat?.messages.findLast((m) => m.topId)?.id
  const withStats = anyStats(vendors ?? [])

  return (
    <>
      <StepHeader title="꽃집 추천" backHref={event.source === 'REGION' ? '/region' : '/confirm'} step={2} />
      {preference && <ConditionBar event={event} preference={preference} withStats={withStats} />}

      <main className="flex-1 space-y-4 px-5 py-5 lg:space-y-6 lg:py-8">
        {(loading || (vendors && !chat)) && <ThinkingBubble />}

        {!loading && vendors === null && (
          <p role="alert" className="py-16 text-center text-sm text-red-600">
            꽃집 목록을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.
          </p>
        )}

        {chat?.messages.map((message) =>
          message.role === 'user' ? (
            <ChatBubble key={message.id} message={{ role: 'user', text: message.text }} />
          ) : (
            <RecommendationBubble
              key={message.id}
              message={message}
              expanded={message.id === lastRecommendationId}
              vendors={vendors ?? []}
              category={chat.preference.category}
              event={event}
              now={now}
              selectedVendorId={selectedVendor?.id ?? null}
              selectedProductId={selectedProduct?.id ?? null}
              onSelect={select}
            />
          ),
        )}

        {busy && <ThinkingBubble />}

        {vendors && vendors.length === 0 && (
          <div className="flex flex-col items-center gap-2 py-6 text-center text-gray-500">
            <SearchX className="size-8" aria-hidden />
            <button type="button" onClick={() => router.push('/region')} className="text-sm font-semibold text-brand-700">
              지역을 처음부터 고르기
            </button>
          </div>
        )}
        <div ref={bottomRef} />
      </main>

      <div className="sticky bottom-0 border-t border-gray-100 bg-white p-4 lg:border-t-0 lg:px-5 lg:pb-6">
        <div className="lg:rounded-3xl lg:border lg:border-gray-200 lg:p-4 lg:shadow-md">
          {preference && <SuggestionChips chips={suggestionChips(preference, !!lastRecommendationId, withStats)} disabled={busy} onSend={(text) => void send(text)} />}
          <form onSubmit={submit} className="flex items-center gap-2">
            <input
              value={input}
              onChange={(e) => setInput(e.target.value)}
              disabled={busy || !chat}
              placeholder="원하는 걸 말씀해 주세요 (예: 10만원 안쪽, 늦으면 안 돼요)"
              aria-label="추천 조건 입력"
              className="min-w-0 flex-1 rounded-full border border-gray-300 px-4 py-2.5 text-sm outline-none focus:border-brand-600 disabled:bg-gray-100"
            />
            <button
              type="submit"
              disabled={busy || !chat || !input.trim()}
              aria-label="보내기"
              className="flex size-10 shrink-0 items-center justify-center rounded-full bg-brand-600 text-white disabled:bg-gray-300"
            >
              <SendHorizontal className="size-5" aria-hidden />
            </button>
          </form>
          {canNext && (
            <div className="mt-3">
              <p className="mb-2 truncate text-xs text-gray-500">
                {selectedVendor.name} · {selectedProduct.name} · {formatPrice(selectedProduct.price)}
              </p>
              <button
                type="button"
                onClick={() => router.push('/order')}
                className="w-full rounded-xl bg-brand-600 py-3.5 text-base font-semibold text-white"
              >
                주문서 작성
              </button>
            </div>
          )}
        </div>
      </div>
    </>
  )
}

export default function VendorsPage() {
  return <DraftGate need="region">{(draft) => <VendorChatView draft={draft} />}</DraftGate>
}

/** 추천 근거·다른 선택지까지 한 줄 기록으로 남긴다(무엇을 보여 줬는지 되짚기 위해). */
function toLogged(m: VendorChatMessage): { role: 'ai' | 'user'; text: string } {
  const extra = [...(m.lines ?? []), ...(m.notes ?? []), ...(m.alternatives ?? []).map((a) => `[${a.tag}] ${a.line}`)]
  return { role: m.role, text: [m.text, ...extra].join('\n') }
}
