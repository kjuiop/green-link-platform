import { eventKindLabel } from '@/lib/event'
import { formatScheduledAt, isValidPhone, scheduleCandidateText } from '@/lib/format'
import { NOTICE_TEXT } from '@/lib/privacyNotice'
import type { EventInfo, EventKind, SenderInfo, SlotKey } from '@/types/wreath'
import { POINT_RATE } from '@/lib/points'

export interface ChatMessage {
  role: 'ai' | 'user'
  text: string
  evidence?: string
}

export type SenderField = 'senderName' | 'senderPhone'

export type ChatStep =
  | { type: 'kind' }
  | { type: 'asking'; slot: SlotKey; back: boolean }
  | { type: 'login' }
  | { type: 'notice' }
  | { type: 'sender'; field: SenderField; back: boolean }
  | { type: 'summary' }

// 온우림 발주 필수값(장소 이름·지역·주소·일시·받는 분)은 건너뛸 수 없다. 대상(고인·주인공)만 선택
export const SLOT_ORDER: SlotKey[] = ['venueName', 'region', 'address', 'scheduledAt', 'targetName', 'receiverName']
export const SKIPPABLE_SLOTS: SlotKey[] = ['targetName']

/**
 * 행사 종류별로 묻는 항목. 근조는 발인·조문 일시를 묻지 않는다(빈소가 차려진 뒤 빨리 받는 경우가 많아
 * 주문서에서 가장 빠른 배송 시간으로 채운다). 부고에서 읽은 일정은 버리지 않고 추천 요약·주문서 안내에 쓴다.
 */
export function slotsFor(kind: EventKind): SlotKey[] {
  return kind === 'FUNERAL' ? SLOT_ORDER.filter((slot) => slot !== 'scheduledAt') : SLOT_ORDER
}

export function isFilled(slot: SlotKey, event: EventInfo): boolean {
  switch (slot) {
    case 'venueName':
      return !!event.venueName.trim()
    case 'region':
      return !!event.sido && !!event.sigungu
    case 'address':
      return !!event.address.trim()
    case 'scheduledAt':
      return !!event.scheduledAt
    case 'targetName':
      return !!event.targetName.trim()
    case 'receiverName':
      return !!(event.receiverName ?? '').trim()
  }
}

export function nextSlot(event: EventInfo, skipped: SlotKey[]): SlotKey | null {
  return slotsFor(event.kind).find((slot) => !isFilled(slot, event) && !skipped.includes(slot)) ?? null
}

export function slotLabel(slot: SlotKey, kind: EventKind): string {
  switch (slot) {
    case 'venueName':
      return kind === 'FUNERAL' ? '장례식장' : '행사 장소'
    case 'region':
      return '배송 지역'
    case 'address':
      return '배송 주소'
    case 'receiverName':
      return '받는 분'
    case 'scheduledAt':
      return kind === 'FUNERAL' ? '발인·조문 일시' : '행사 일시'
    case 'targetName':
      return kind === 'FUNERAL' ? '상주·고인' : '신랑·신부·주인공'
  }
}

export function slotValue(slot: SlotKey, event: EventInfo): string {
  switch (slot) {
    case 'venueName':
      return event.venueName
    case 'region':
      return event.sido && event.sigungu ? `${event.sido} ${event.sigungu}` : ''
    case 'address':
      return event.address
    case 'receiverName':
      return event.receiverName ?? ''
    case 'scheduledAt':
      return formatScheduledAt(event.scheduledAt)
    case 'targetName':
      return event.targetName
  }
}

export function questionFor(slot: SlotKey, event: EventInfo): string {
  switch (slot) {
    case 'venueName':
      if (event.kind === 'FUNERAL') return '장례식장 이름을 알려 주세요. 호실까지 알면 같이 적어 주세요.'
      if (event.kind === 'WEDDING') return '예식장 이름을 알려 주세요. 홀 이름까지 알면 같이 적어 주세요.'
      return '행사가 열리는 장소를 알려 주세요.'
    case 'region':
      return event.venueName.trim()
        ? `'${event.venueName.trim()}'은(는) 어느 지역에 있나요?`
        : '화환을 보낼 지역을 골라 주세요.'
    case 'address':
      return event.venueName.trim()
        ? `'${event.venueName.trim()}' 주소를 알려 주세요. 꽃집이 배송할 때 써요.`
        : '화환을 배송할 주소를 알려 주세요.'
    case 'receiverName':
      if (event.kind === 'FUNERAL') return '화환을 받으실 분(상주) 성함을 알려 주세요.'
      if (event.kind === 'WEDDING') return '화환을 받으실 분(혼주 또는 신랑·신부) 성함을 알려 주세요.'
      return '화환을 받으실 분 성함을 알려 주세요.'
    case 'scheduledAt':
      if (event.scheduleCandidates.length > 1) {
        return '일정이 여러 개 보여요. 화환이 도착해야 하는 일정을 골라 주세요. 다른 시간이면 직접 알려 주세요.'
      }
      if (event.scheduleCandidates.length === 1) {
        return `${scheduleCandidateText(event.scheduleCandidates[0])} 일정에 맞춰 보낼까요? 다른 시간이면 직접 알려 주세요.`
      }
      return event.kind === 'FUNERAL'
        ? '발인(또는 조문) 일시를 알려 주세요. 예) 내일 오전 8시'
        : '행사 일시를 알려 주세요. 예) 12월 6일 낮 12시 30분'
    case 'targetName':
      return event.kind === 'FUNERAL'
        ? '상주 또는 고인 성함을 알려 주세요. 모르면 건너뛰어도 돼요.'
        : '신랑·신부 또는 주인공 성함을 알려 주세요. 모르면 건너뛰어도 돼요.'
  }
}

export const LOGIN_QUESTION = `로그인하면 보내는 분 정보가 자동으로 채워지고, 이전 주문 확인과 포인트 적립(주문금액의 ${POINT_RATE * 100}%)도 돼요. 로그인할까요?`

export function senderQuestion(field: SenderField): string {
  return field === 'senderName'
    ? '보내는 분 성함을 알려 주세요.'
    : '배송 완료 사진을 받을 휴대폰 번호를 알려 주세요.'
}

export function isSenderFilled(sender: SenderInfo): boolean {
  return !!sender.name.trim() && isValidPhone(sender.phone)
}

export function nextStep(
  event: EventInfo,
  skipped: SlotKey[],
  sender: SenderInfo,
  loginAsked: boolean,
  noticeAcked: boolean,
): { step: ChatStep; text: string } {
  const slot = nextSlot(event, skipped)
  if (slot) return { step: { type: 'asking', slot, back: false }, text: questionFor(slot, event) }
  if (!loginAsked) return { step: { type: 'login' }, text: LOGIN_QUESTION }
  if (!noticeAcked) return { step: { type: 'notice' }, text: NOTICE_TEXT }
  if (!sender.name.trim()) {
    return { step: { type: 'sender', field: 'senderName', back: false }, text: senderQuestion('senderName') }
  }
  if (!isValidPhone(sender.phone)) {
    return { step: { type: 'sender', field: 'senderPhone', back: false }, text: senderQuestion('senderPhone') }
  }
  return { step: { type: 'summary' }, text: SUMMARY_MESSAGE }
}

export const KIND_QUESTION = '어떤 행사에 보내는 화환인가요?'
export const SUMMARY_MESSAGE = '마지막으로 확인해 주세요. 화환은 장소와 일시가 틀리면 되돌리기 어려워요.'

export interface ChatSeed {
  messages: ChatMessage[]
  step: ChatStep
}

export function initChat(event: EventInfo, sender: SenderInfo, loginAsked: boolean, noticeAcked: boolean): ChatSeed {
  const filled = slotsFor(event.kind).filter((slot) => isFilled(slot, event))
  const hasHint = filled.length > 0 || (event.kind !== 'FUNERAL' && event.scheduleCandidates.length > 0)

  if (!hasHint && event.kindPreset) {
    const next = nextStep(event, [], sender, loginAsked, noticeAcked)
    return {
      messages: [
        {
          role: 'ai',
          text: `${eventKindLabel(event.kind)} 화환을 보내실 곳${event.kind === 'FUNERAL' ? '을' : '과 일시를'} 여쭤볼게요.`,
        },
        { role: 'ai', text: next.text },
      ],
      step: next.step,
    }
  }

  if (!hasHint) {
    return {
      messages: [
        { role: 'ai', text: '내용을 읽지 못했어요. 몇 가지만 알려 주세요.' },
        { role: 'ai', text: KIND_QUESTION },
      ],
      step: { type: 'kind' },
    }
  }

  const messages: ChatMessage[] = [
    { role: 'ai', text: '이렇게 읽었어요. 원문과 함께 보여 드릴게요.' },
    ...filled.map<ChatMessage>((slot) => ({
      role: 'ai',
      text: `${slotLabel(slot, event.kind)}: ${slotValue(slot, event)}`,
      evidence: event.evidence[slot],
    })),
  ]

  const next = nextStep(event, [], sender, loginAsked, noticeAcked)
  if (next.step.type === 'asking') {
    // 일정 후보가 있으면 일정은 '못 읽은' 게 아니라 고를 차례라 목록에서 뺀다
    const missing = slotsFor(event.kind).filter((slot) => !isFilled(slot, event))
      .filter((slot) => !(slot === 'scheduledAt' && event.scheduleCandidates.length > 0))
      .map((slot) => slotLabel(slot, event.kind))
    if (missing.length > 0) {
      messages.push({ role: 'ai', text: `읽지 못한 항목이 있어요: ${missing.join(', ')}. 하나씩 여쭤볼게요.` })
    }
  }
  messages.push({ role: 'ai', text: next.text })
  return { messages, step: next.step }
}
