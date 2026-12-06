'use client'

import { useEffect, useRef, useState } from 'react'
import Link from 'next/link'
import { Loader2 } from 'lucide-react'
import { StepHeader } from '@/components/Header'
import { ChatBubble } from '@/components/chat/ChatBubble'
import { PhoneAnswer, TextAnswer } from '@/components/chat/AnswerInputs'
import { OrderSummary } from '@/components/OrderSummary'
import { logMessages } from '@/lib/conversationLog'
import type { ChatMessage } from '@/lib/conversation'
import { orderStore } from '@/lib/draft/draftStore'
import { formatScheduledAt } from '@/lib/format'
import { extractOrderNo, takeInquiry } from '@/lib/orderInquiry'
import { lookupWithCache, mergeLatest, progressReply, refreshable } from '@/lib/orderProgress'
import type { Order } from '@/types/wreath'

/** 고를 수 있게 보여 주는 이 기기 최근 주문 수 */
const PICK_LIMIT = 3

type Step =
  | { type: 'start' }
  | { type: 'pick' }
  | { type: 'orderNo' }
  | { type: 'phone'; orderNo: string }
  | { type: 'loading' }
  | { type: 'answered'; order: Order }
  | { type: 'error'; orderNo: string; phone: string; local: Order | null }

const ASK_ORDER_NO = '주문번호를 알려 주세요. 주문을 마친 화면에서 확인할 수 있어요. (예: S-20261204-ABC234)'
const ASK_PHONE = '본인 확인을 위해 주문할 때 입력한 보내는 분 휴대폰 번호를 알려 주세요.'
const NOT_FOUND = '주문을 찾지 못했어요. 주문번호와 휴대폰 번호를 다시 확인해 주세요.'
const FAILED = '지금은 확인하지 못했어요. 잠시 후 다시 시도해 주세요.'

function localOrders(): Order[] {
  return orderStore
    .getSnapshot()
    .filter(refreshable)
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
    .slice(0, PICK_LIMIT)
}

function pickLabel(o: Order): string {
  const place = o.form.placeName || o.event.venueName || o.form.address
  return [place, o.productName, formatScheduledAt(o.form.deliveryAt)].filter(Boolean).join(' · ')
}

export default function AskPage() {
  const [messages, setMessages] = useState<ChatMessage[]>([])
  const [step, setStep] = useState<Step>({ type: 'start' })
  const [candidates, setCandidates] = useState<Order[]>([])
  const [showDetail, setShowDetail] = useState(false)
  const startedRef = useRef(false)
  const loggedRef = useRef(0)
  const bottomRef = useRef<HTMLDivElement>(null)

  const add = (...items: ChatMessage[]) => setMessages((prev) => [...prev, ...items])

  async function check(orderNo: string, phone: string, local: Order | null) {
    setStep({ type: 'loading' })
    try {
      const found = await lookupWithCache(orderNo, phone)
      if (!found) {
        add({ role: 'ai', text: NOT_FOUND }, { role: 'ai', text: ASK_ORDER_NO })
        setStep({ type: 'orderNo' })
        return
      }
      const order = local ? mergeLatest(local, found) : found
      add({ role: 'ai', text: progressReply(order) })
      setShowDetail(false)
      setStep({ type: 'answered', order })
    } catch {
      add({ role: 'ai', text: FAILED })
      setStep({ type: 'error', orderNo, phone, local })
    }
  }

  /** 주문번호로 확인: 이 기기 주문이면 저장된 휴대폰으로 바로, 아니면 휴대폰을 묻는다 */
  function checkOrderNo(orderNo: string) {
    const local = orderStore.getSnapshot().find((o) => o.orderNo === orderNo && refreshable(o)) ?? null
    if (local) {
      void check(orderNo, local.form.senderPhone, local)
      return
    }
    add({ role: 'ai', text: ASK_PHONE })
    setStep({ type: 'phone', orderNo })
  }

  /** 어느 주문인지 정한다: 이 기기 주문 1건이면 바로, 여러 건이면 고르기, 없으면 주문번호 묻기 */
  function chooseOrder(exclude?: string) {
    const list = localOrders().filter((o) => o.orderNo !== exclude)
    setCandidates(list)
    if (list.length === 1 && !exclude) {
      void check(list[0].orderNo, list[0].form.senderPhone, list[0])
    } else if (list.length > 0) {
      add({ role: 'ai', text: '어느 주문을 확인할까요?' })
      setStep({ type: 'pick' })
    } else {
      add({ role: 'ai', text: ASK_ORDER_NO })
      setStep({ type: 'orderNo' })
    }
  }

  useEffect(() => {
    // StrictMode 에서 두 번 돌아도 넘겨받은 문장은 한 번만 쓴다
    if (startedRef.current) return
    startedRef.current = true
    void Promise.resolve().then(() => {
      const question = takeInquiry()
      add(...(question ? [{ role: 'user' as const, text: question }] : []), {
        role: 'ai',
        text: '주문하신 화환 진행 상황을 확인해 드릴게요.',
      })
      const orderNo = question ? extractOrderNo(question) : null
      if (orderNo) checkOrderNo(orderNo)
      else chooseOrder()
    })
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' })
  }, [messages.length, step.type, showDetail])

  // 대화 기록: 새로 붙은 메시지만 보낸다(실패해도 화면엔 영향 없음)
  useEffect(() => {
    if (messages.length <= loggedRef.current) return
    logMessages('HOME', messages.slice(loggedRef.current))
    loggedRef.current = messages.length
  }, [messages])

  function renderAnswer() {
    switch (step.type) {
      case 'start':
      case 'loading':
        return (
          <p className="flex items-center justify-center gap-2 py-2 text-sm text-gray-500">
            <Loader2 className="size-4 animate-spin" aria-hidden />
            확인하고 있어요
          </p>
        )
      case 'pick':
        return (
          <div className="flex flex-col gap-2">
            {candidates.map((o) => (
              <button
                key={o.orderNo}
                type="button"
                onClick={() => {
                  add({ role: 'user', text: pickLabel(o) })
                  void check(o.orderNo, o.form.senderPhone, o)
                }}
                className="rounded-xl border border-gray-200 px-4 py-3 text-left text-sm text-gray-800"
              >
                {pickLabel(o)}
              </button>
            ))}
            <button
              type="button"
              onClick={() => {
                add({ role: 'user', text: '다른 주문이에요' }, { role: 'ai', text: ASK_ORDER_NO })
                setStep({ type: 'orderNo' })
              }}
              className="text-sm font-medium text-gray-500 underline"
            >
              다른 주문이에요
            </button>
          </div>
        )
      case 'orderNo':
        return (
          <TextAnswer
            placeholder="S-20261204-ABC234"
            onSubmit={(value) => {
              add({ role: 'user', text: value })
              const orderNo = extractOrderNo(value)
              if (!orderNo) {
                add({ role: 'ai', text: `주문번호 형식이 아니에요. ${ASK_ORDER_NO}` })
                return
              }
              checkOrderNo(orderNo)
            }}
          />
        )
      case 'phone':
        return (
          <PhoneAnswer
            onSubmit={(phone) => {
              add({ role: 'user', text: phone })
              void check(step.orderNo, phone, null)
            }}
          />
        )
      case 'error':
        return (
          <button
            type="button"
            onClick={() => void check(step.orderNo, step.phone, step.local)}
            className="w-full rounded-xl bg-brand-600 py-3 text-base font-semibold text-white"
          >
            다시 확인하기
          </button>
        )
      case 'answered':
        return (
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => setShowDetail((v) => !v)}
              className="rounded-full border border-gray-200 px-4 py-2 text-sm text-gray-700"
            >
              {showDetail ? '자세히 닫기' : '주문 자세히 보기'}
            </button>
            <button
              type="button"
              onClick={() => {
                add({ role: 'user', text: '다른 주문 확인' })
                chooseOrder(step.order.orderNo)
              }}
              className="rounded-full border border-gray-200 px-4 py-2 text-sm text-gray-700"
            >
              다른 주문 확인
            </button>
            <Link href="/" className="rounded-full border border-gray-200 px-4 py-2 text-sm text-gray-700">
              처음으로
            </Link>
          </div>
        )
    }
  }

  return (
    <>
      <StepHeader title="주문 문의" backHref="/" />
      <main className="flex-1 space-y-3 px-5 py-5 lg:space-y-6 lg:py-8">
        {messages.map((message, index) => (
          <ChatBubble key={index} message={message} />
        ))}
        {step.type === 'answered' && showDetail && <OrderSummary order={step.order} />}
        <div ref={bottomRef} />
      </main>
      <div className="sticky bottom-0 border-t border-gray-100 bg-white p-4 lg:border-t-0 lg:px-5 lg:pb-6">
        <div className="lg:rounded-3xl lg:border lg:border-gray-200 lg:p-4 lg:shadow-md">{renderAnswer()}</div>
      </div>
    </>
  )
}
