'use client'

import { useEffect, useReducer, useRef } from 'react'
import { useRouter } from 'next/navigation'
import { PencilLine } from 'lucide-react'
import { StepHeader } from '@/components/Header'
import { DraftGate } from '@/components/DraftGate'
import { ChatBubble } from '@/components/chat/ChatBubble'
import { KindAnswer, RegionAnswer, ScheduleAnswer, TextAnswer } from '@/components/chat/AnswerInputs'
import { EventSummaryCard } from '@/components/chat/EventSummaryCard'
import {
  KIND_QUESTION,
  SUMMARY_MESSAGE,
  initChat,
  nextSlot,
  questionFor,
  type ChatMessage,
  type ChatStep,
} from '@/lib/conversation'
import { draftStore, patchDraft } from '@/lib/draft/draftStore'
import { computeMissing, eventKindLabel } from '@/lib/event'
import { formatScheduledAt } from '@/lib/format'
import type { EventInfo, EventKind, SlotKey } from '@/types/wreath'

interface ChatState {
  event: EventInfo
  messages: ChatMessage[]
  step: ChatStep
  skipped: SlotKey[]
}

type Action =
  | { type: 'answer'; slot: SlotKey; patch: Partial<EventInfo>; evidence?: string; userText: string; echo?: string }
  | { type: 'skip'; slot: SlotKey }
  | { type: 'kind'; kind: EventKind }
  | { type: 'edit'; slot: SlotKey }
  | { type: 'editKind' }

function init(event: EventInfo): ChatState {
  return { event, skipped: [], ...initChat(event) }
}

function advance(event: EventInfo, skipped: SlotKey[], messages: ChatMessage[]): ChatState {
  const next = nextSlot(event, skipped)
  if (!next) {
    return { event, skipped, messages: [...messages, { role: 'ai', text: SUMMARY_MESSAGE }], step: { type: 'summary' } }
  }
  return {
    event,
    skipped,
    messages: [...messages, { role: 'ai', text: questionFor(next, event) }],
    step: { type: 'asking', slot: next, back: false },
  }
}

function reducer(state: ChatState, action: Action): ChatState {
  switch (action.type) {
    case 'answer': {
      const evidence = { ...state.event.evidence }
      if (action.evidence) evidence[action.slot] = action.evidence
      else delete evidence[action.slot]
      if (action.slot === 'venueName' || action.slot === 'region') delete evidence.region
      const staleAddress = action.slot === 'venueName' || action.slot === 'region' ? { address: '' } : {}
      const event = { ...state.event, ...action.patch, ...staleAddress, evidence }
      const skipped = state.skipped.filter((slot) => slot !== action.slot)
      const messages: ChatMessage[] = [...state.messages, { role: 'user', text: action.userText }]
      if (action.echo) messages.push({ role: 'ai', text: action.echo })
      if (state.step.type === 'asking' && state.step.back) {
        return { event, skipped, messages: [...messages, { role: 'ai', text: SUMMARY_MESSAGE }], step: { type: 'summary' } }
      }
      return advance(event, skipped, messages)
    }
    case 'skip': {
      const skipped = [...state.skipped, action.slot]
      const messages: ChatMessage[] = [...state.messages, { role: 'user', text: '건너뛸게요' }]
      return advance(state.event, skipped, messages)
    }
    case 'kind': {
      const event = { ...state.event, kind: action.kind }
      const messages: ChatMessage[] = [...state.messages, { role: 'user', text: eventKindLabel(action.kind) }]
      return advance(event, state.skipped, messages)
    }
    case 'edit':
      return {
        ...state,
        messages: [...state.messages, { role: 'ai', text: questionFor(action.slot, state.event) }],
        step: { type: 'asking', slot: action.slot, back: true },
      }
    case 'editKind':
      return { ...state, messages: [...state.messages, { role: 'ai', text: KIND_QUESTION }], step: { type: 'kind' } }
  }
}

function ChatView({ initial }: { initial: EventInfo }) {
  const router = useRouter()
  const [state, dispatch] = useReducer(reducer, initial, init)
  const bottomRef = useRef<HTMLDivElement>(null)
  const { event, messages, step } = state

  useEffect(() => {
    if (draftStore.getSnapshot().event !== event) patchDraft({ event })
  }, [event])

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' })
  }, [messages.length])

  function goDirectInput() {
    patchDraft({ event: { ...event, missingFields: computeMissing(event) }, vendor: null, product: null, vendorChat: null })
    router.push('/confirm')
  }

  function confirm() {
    patchDraft({ event: { ...event, missingFields: computeMissing(event) }, vendor: null, product: null, vendorChat: null })
    router.push('/vendors')
  }

  function renderAnswer() {
    const key = messages.length
    if (step.type === 'kind') {
      return <KindAnswer key={key} value={event.kind} onSelect={(kind) => dispatch({ type: 'kind', kind })} />
    }
    if (step.type !== 'asking') return null
    switch (step.slot) {
      case 'venueName':
        return (
          <TextAnswer
            key={key}
            placeholder={event.kind === 'FUNERAL' ? '예) 서울아산병원 장례식장' : '예) 더채플앤호텔'}
            onSubmit={(value) =>
              dispatch({ type: 'answer', slot: 'venueName', patch: { venueName: value }, userText: value })
            }
          />
        )
      case 'region':
        return (
          <RegionAnswer
            key={key}
            onSubmit={(sido, sigungu) =>
              dispatch({ type: 'answer', slot: 'region', patch: { sido, sigungu }, userText: `${sido} ${sigungu}` })
            }
          />
        )
      case 'scheduledAt':
        return (
          <ScheduleAnswer
            key={key}
            candidates={event.scheduleCandidates}
            onPickCandidate={(candidate) =>
              dispatch({
                type: 'answer',
                slot: 'scheduledAt',
                patch: { scheduledAt: candidate.value },
                evidence: candidate.evidence,
                userText: candidate.label,
              })
            }
            onSubmit={(value, typed, interpreted) =>
              dispatch({
                type: 'answer',
                slot: 'scheduledAt',
                patch: { scheduledAt: value },
                userText: typed,
                echo: interpreted ? `${formatScheduledAt(value)}(으)로 이해했어요.` : undefined,
              })
            }
          />
        )
      case 'targetName':
        return (
          <TextAnswer
            key={key}
            placeholder="성함"
            onSubmit={(value) =>
              dispatch({ type: 'answer', slot: 'targetName', patch: { targetName: value }, userText: value })
            }
            onSkip={() => dispatch({ type: 'skip', slot: 'targetName' })}
          />
        )
    }
  }

  const answer = renderAnswer()

  return (
    <>
      <StepHeader title="행사 정보 확인" backHref="/" step={1} />
      <main className="flex-1 space-y-3 px-5 py-5 lg:space-y-6 lg:py-8">
        {messages.map((message, index) => (
          <ChatBubble key={index} message={message} />
        ))}
        {step.type === 'summary' && (
          <EventSummaryCard
            event={event}
            onEdit={(slot) => dispatch({ type: 'edit', slot })}
            onEditKind={() => dispatch({ type: 'editKind' })}
            onConfirm={confirm}
          />
        )}
        <div ref={bottomRef} />
      </main>
      <div className="sticky bottom-0 border-t border-gray-100 bg-white p-4 lg:border-t-0 lg:px-5 lg:pb-6">
        <div className="lg:rounded-3xl lg:border lg:border-gray-200 lg:p-4 lg:shadow-md">
          {answer}
          <button
            type="button"
            onClick={goDirectInput}
            className="mt-3 flex items-center gap-1.5 text-sm font-medium text-gray-500"
          >
            <PencilLine className="size-4" aria-hidden />
            한 번에 직접 입력할래요
          </button>
        </div>
      </div>
    </>
  )
}

export default function ChatPage() {
  return <DraftGate need="event">{({ event }) => <ChatView initial={event} />}</DraftGate>
}
