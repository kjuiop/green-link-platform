'use client'

import { useEffect, useReducer, useRef } from 'react'
import { useRouter } from 'next/navigation'
import { PencilLine } from 'lucide-react'
import { StepHeader } from '@/components/Header'
import { DraftGate } from '@/components/DraftGate'
import { ChatBubble } from '@/components/chat/ChatBubble'
import { KindAnswer, LoginAnswer, NoticeAnswer, PhoneAnswer, PlaceAnswer, RegionAnswer, ScheduleAnswer, TextAnswer } from '@/components/chat/AnswerInputs'
import { EventSummaryCard } from '@/components/chat/EventSummaryCard'
import {
  KIND_QUESTION,
  SUMMARY_MESSAGE,
  initChat,
  nextSlot,
  isSenderFilled,
  nextStep,
  questionFor,
  senderQuestion,
  type ChatMessage,
  type ChatStep,
  type SenderField,
} from '@/lib/conversation'
import { useMember } from '@/lib/auth/authStore'
import { draftStore, patchDraft } from '@/lib/draft/draftStore'
import { logMessages, logNoticeAck } from '@/lib/conversationLog'
import { NOTICE_ACK_LABEL, NOTICE_TEXT, NOTICE_VERSION } from '@/lib/privacyNotice'
import { computeMissing, eventKindLabel, suggestedReceiver } from '@/lib/event'
import { formatScheduledAt, scheduleCandidateText } from '@/lib/format'
import type { EventInfo, EventKind, Member, SenderInfo, SlotKey } from '@/types/wreath'

interface ChatState {
  event: EventInfo
  messages: ChatMessage[]
  step: ChatStep
  skipped: SlotKey[]
  sender: SenderInfo
  loginAsked: boolean
  noticeAcked: boolean
}

interface ChatInit {
  event: EventInfo
  member: Member | null
}

type Action =
  | { type: 'answer'; slot: SlotKey; patch: Partial<EventInfo>; evidence?: string; userText: string; echo?: string }
  | { type: 'skip'; slot: SlotKey }
  | { type: 'kind'; kind: EventKind }
  | { type: 'edit'; slot: SlotKey }
  | { type: 'editKind' }
  | { type: 'login'; member: Member }
  | { type: 'memberArrived'; member: Member }
  | { type: 'guest' }
  | { type: 'ackNotice' }
  | { type: 'sender'; field: SenderField; value: string }
  | { type: 'editSender'; field: SenderField }

function init({ event: initial, member }: ChatInit): ChatState {
  // 읽은 상주·혼주가 있으면 받는 분으로 미리 채운다(없으면 대화에서 묻는다)
  const event = { ...initial, receiverName: initial.receiverName || suggestedReceiver(initial) }
  const saved = draftStore.getSnapshot().sender
  const base: SenderInfo = saved ?? { name: '', phone: '' }
  const sender: SenderInfo = member
    ? { name: base.name || member.name, phone: base.phone || (member.phone ?? '') }
    : base
  const loginAsked = !!member || isSenderFilled(sender)
  const noticeAcked = !!draftStore.getSnapshot().noticeAckAt
  return { event, skipped: [], sender, loginAsked, noticeAcked, ...initChat(event, sender, loginAsked, noticeAcked) }
}

function advance(
  base: Pick<ChatState, 'event' | 'skipped' | 'sender' | 'loginAsked' | 'noticeAcked'>,
  messages: ChatMessage[],
): ChatState {
  const next = nextStep(base.event, base.skipped, base.sender, base.loginAsked, base.noticeAcked)
  return { ...base, messages: [...messages, { role: 'ai', text: next.text }], step: next.step }
}

function reducer(state: ChatState, action: Action): ChatState {
  switch (action.type) {
    case 'answer': {
      const evidence = { ...state.event.evidence }
      if (action.evidence) evidence[action.slot] = action.evidence
      else delete evidence[action.slot]
      if (action.slot === 'venueName' || action.slot === 'region') delete evidence.region
      // 장소·지역이 바뀌면 이전 주소는 맞지 않는다. 장소 후보를 고른 경우(patch 에 주소)만 새 주소를 쓴다
      const staleAddress =
        (action.slot === 'venueName' || action.slot === 'region') && !action.patch.address ? { address: '' } : {}
      const event = { ...state.event, ...action.patch, ...staleAddress, evidence }
      const skipped = state.skipped.filter((slot) => slot !== action.slot)
      const messages: ChatMessage[] = [...state.messages, { role: 'user', text: action.userText }]
      if (action.echo) messages.push({ role: 'ai', text: action.echo })
      // 요약에서 고친 경우 요약으로 돌아간다. 단 장소·지역을 바꿔 주소가 비는 등 필수 항목이 비면 그 질문부터 이어간다
      if (state.step.type === 'asking' && state.step.back && nextSlot(event, skipped) === null) {
        return { ...state, event, skipped, messages: [...messages, { role: 'ai', text: SUMMARY_MESSAGE }], step: { type: 'summary' } }
      }
      return advance({ ...state, event, skipped }, messages)
    }
    case 'skip': {
      const skipped = [...state.skipped, action.slot]
      const messages: ChatMessage[] = [...state.messages, { role: 'user', text: '건너뛸게요' }]
      return advance({ ...state, skipped }, messages)
    }
    case 'kind': {
      const event = { ...state.event, kind: action.kind }
      const messages: ChatMessage[] = [...state.messages, { role: 'user', text: eventKindLabel(action.kind) }]
      return advance({ ...state, event }, messages)
    }
    case 'login': {
      const sender = { name: action.member.name, phone: action.member.phone ?? state.sender.phone }
      const messages: ChatMessage[] = [
        ...state.messages,
        { role: 'user', text: '로그인했어요' },
        { role: 'ai', text: `${action.member.nickname}님, 로그인됐어요. 보내는 분 정보는 계정 정보로 채워 둘게요.` },
      ]
      return advance({ ...state, sender, loginAsked: true }, messages)
    }
    case 'memberArrived': {
      // 로그인 질문 중이면 대화로 답하고, 다른 단계면 대화를 끊지 않고 보내는 분 빈 칸만 채운 뒤 로그인 질문을 건너뛴다
      if (state.step.type === 'login') return reducer(state, { type: 'login', member: action.member })
      const sender = {
        name: state.sender.name || action.member.name,
        phone: state.sender.phone || (action.member.phone ?? ''),
      }
      return { ...state, sender, loginAsked: true }
    }
    case 'guest': {
      const messages: ChatMessage[] = [...state.messages, { role: 'user', text: '아니요, 직접 입력할게요' }]
      return advance({ ...state, loginAsked: true }, messages)
    }
    case 'ackNotice': {
      const messages: ChatMessage[] = [...state.messages, { role: 'user', text: NOTICE_ACK_LABEL }]
      return advance({ ...state, noticeAcked: true }, messages)
    }
    case 'sender': {
      const sender = action.field === 'senderName' ? { ...state.sender, name: action.value } : { ...state.sender, phone: action.value }
      const messages: ChatMessage[] = [...state.messages, { role: 'user', text: action.value }]
      if (state.step.type === 'sender' && state.step.back) {
        return { ...state, sender, messages: [...messages, { role: 'ai', text: SUMMARY_MESSAGE }], step: { type: 'summary' } }
      }
      return advance({ ...state, sender }, messages)
    }
    case 'editSender':
      return {
        ...state,
        messages: [...state.messages, { role: 'ai', text: senderQuestion(action.field) }],
        step: { type: 'sender', field: action.field, back: true },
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
  const member = useMember()
  const [state, dispatch] = useReducer(reducer, { event: initial, member }, init)
  // 로그인 화면(아이디·카카오)에서 돌아오면 회원 정보가 조금 늦게 들어온다(MemberSync). 그때 보내는 분을 채운다
  if (member && !state.loginAsked) dispatch({ type: 'memberArrived', member })
  const bottomRef = useRef<HTMLDivElement>(null)
  const { event, messages, step, sender } = state

  useEffect(() => {
    if (draftStore.getSnapshot().event !== event) patchDraft({ event })
  }, [event])

  useEffect(() => {
    patchDraft({ sender })
  }, [sender])

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' })
  }, [messages.length])

  // 대화 기록: 새로 붙은 메시지만 보낸다(새로고침하면 처음부터 다시 그려져 일부 중복될 수 있음)
  const loggedRef = useRef(0)
  useEffect(() => {
    if (messages.length <= loggedRef.current) return
    logMessages('EVENT', messages.slice(loggedRef.current))
    loggedRef.current = messages.length
  }, [messages])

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
    if (step.type === 'login') {
      return (
        <LoginAnswer
          key={key}
          onGuest={() => dispatch({ type: 'guest' })}
        />
      )
    }
    if (step.type === 'notice') {
      return (
        <NoticeAnswer
          key={key}
          onAck={() => {
            // 확인 일시: draft(같은 주문에서 다시 묻지 않음) + 대화 기록 NOTICE_ACK(서버 저장 시각)
            patchDraft({ noticeAckAt: new Date().toISOString() })
            logNoticeAck('EVENT', NOTICE_VERSION, NOTICE_TEXT)
            dispatch({ type: 'ackNotice' })
          }}
        />
      )
    }
    if (step.type === 'sender') {
      return step.field === 'senderName' ? (
        <TextAnswer
          key={key}
          placeholder="성함"
          onSubmit={(value) => dispatch({ type: 'sender', field: 'senderName', value })}
        />
      ) : (
        <PhoneAnswer key={key} onSubmit={(value) => dispatch({ type: 'sender', field: 'senderPhone', value })} />
      )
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
      case 'region': {
        const pickRegion = (sido: string, sigungu: string) =>
          dispatch({ type: 'answer', slot: 'region', patch: { sido, sigungu }, userText: `${sido} ${sigungu}` })
        if (!event.venueName.trim()) return <RegionAnswer key={key} onSubmit={pickRegion} />
        return (
          <PlaceAnswer
            key={key}
            venueName={event.venueName}
            onRegion={pickRegion}
            onPick={(place) =>
              dispatch({
                type: 'answer',
                slot: 'region',
                patch: { sido: place.sido, sigungu: place.sigungu, address: place.roadAddress || place.address },
                userText: `${place.name} (${place.roadAddress || place.address})`,
              })
            }
          />
        )
      }
      case 'scheduledAt':
        return (
          <ScheduleAnswer
            key={key}
            eventKind={event.kind}
            candidates={event.scheduleCandidates}
            onPickCandidate={(candidate) =>
              dispatch({
                type: 'answer',
                slot: 'scheduledAt',
                patch: { scheduledAt: candidate.value },
                evidence: candidate.evidence,
                userText: scheduleCandidateText(candidate),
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
      case 'address':
        return (
          <TextAnswer
            key={key}
            placeholder="예) 서울 송파구 올림픽로43길 88"
            onSubmit={(value) =>
              dispatch({ type: 'answer', slot: 'address', patch: { address: value }, userText: value })
            }
          />
        )
      case 'receiverName':
        return (
          <TextAnswer
            key={key}
            placeholder="성함"
            onSubmit={(value) =>
              dispatch({ type: 'answer', slot: 'receiverName', patch: { receiverName: value }, userText: value })
            }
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
            sender={sender}
            onEditSender={(field) => dispatch({ type: 'editSender', field })}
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
