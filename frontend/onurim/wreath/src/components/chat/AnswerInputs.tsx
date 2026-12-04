'use client'

import { useState } from 'react'
import { CalendarDays, Loader2, Send } from 'lucide-react'
import { KakaoLoginButton } from '@/components/auth/KakaoLoginButton'
import { Chips, inputClass } from '@/components/Field'
import { RegionPicker } from '@/components/RegionPicker'
import { interpretAnswer } from '@/lib/api/wreathApi'
import { EVENT_KINDS } from '@/lib/event'
import { NOTICE_ACK_LABEL } from '@/lib/privacyNotice'
import { formatPhoneInput, formatScheduledAt, isValidPhone } from '@/lib/format'
import type { EventKind, Member, ScheduleCandidate } from '@/types/wreath'

const primaryButton =
  'flex size-11 shrink-0 items-center justify-center rounded-full bg-brand-600 text-white disabled:bg-gray-300'

export function KindAnswer({ value, onSelect }: { value: EventKind; onSelect: (kind: EventKind) => void }) {
  return <Chips label="행사 종류" options={EVENT_KINDS} value={value} onChange={onSelect} />
}

export function TextAnswer({
  placeholder,
  onSubmit,
  onSkip,
}: {
  placeholder: string
  onSubmit: (value: string) => void
  onSkip?: () => void
}) {
  const [value, setValue] = useState('')
  const trimmed = value.trim()

  function submit() {
    if (trimmed) onSubmit(trimmed)
  }

  return (
    <div>
      <form
        className="flex items-center gap-2"
        onSubmit={(e) => {
          e.preventDefault()
          submit()
        }}
      >
        <input
          value={value}
          onChange={(e) => setValue(e.target.value)}
          placeholder={placeholder}
          aria-label={placeholder}
          className={inputClass}
        />
        <button type="submit" disabled={!trimmed} aria-label="보내기" className={primaryButton}>
          <Send className="size-5" aria-hidden />
        </button>
      </form>
      {onSkip && (
        <button type="button" onClick={onSkip} className="mt-2 text-sm font-medium text-gray-500 underline">
          모르겠어요, 건너뛸게요
        </button>
      )}
    </div>
  )
}

export function LoginAnswer({ onLoggedIn, onGuest }: { onLoggedIn: (member: Member) => void; onGuest: () => void }) {
  return (
    <div className="space-y-2">
      <KakaoLoginButton onLoggedIn={onLoggedIn} label="카카오로 로그인" className="w-full" />
      <button
        type="button"
        onClick={onGuest}
        className="w-full rounded-xl border border-gray-300 py-3 text-sm font-medium text-gray-700"
      >
        아니요, 직접 입력할게요
      </button>
    </div>
  )
}

export function NoticeAnswer({ onAck }: { onAck: () => void }) {
  return (
    <button
      type="button"
      onClick={onAck}
      className="w-full rounded-xl bg-gray-900 py-3 text-sm font-semibold text-white"
    >
      {NOTICE_ACK_LABEL}
    </button>
  )
}

export function PhoneAnswer({ onSubmit }: { onSubmit: (phone: string) => void }) {
  const [value, setValue] = useState('')
  const valid = isValidPhone(value)

  return (
    <form
      className="flex items-center gap-2"
      onSubmit={(e) => {
        e.preventDefault()
        if (valid) onSubmit(value)
      }}
    >
      <input
        value={value}
        onChange={(e) => setValue(formatPhoneInput(e.target.value))}
        inputMode="numeric"
        autoComplete="tel"
        placeholder="010-0000-0000"
        aria-label="휴대폰 번호"
        className={inputClass}
      />
      <button type="submit" disabled={!valid} aria-label="보내기" className={primaryButton}>
        <Send className="size-5" aria-hidden />
      </button>
    </form>
  )
}

export function RegionAnswer({ onSubmit }: { onSubmit: (sido: string, sigungu: string) => void }) {
  const [region, setRegion] = useState({ sido: '', sigungu: '' })
  const ready = !!region.sido && !!region.sigungu

  return (
    <div className="space-y-2">
      <RegionPicker
        sido={region.sido}
        sigungu={region.sigungu}
        onChange={(sido, sigungu) => setRegion({ sido, sigungu })}
      />
      <button
        type="button"
        disabled={!ready}
        onClick={() => onSubmit(region.sido, region.sigungu)}
        className="w-full rounded-xl bg-brand-600 py-3 text-sm font-semibold text-white disabled:bg-gray-300"
      >
        이 지역으로 할게요
      </button>
    </div>
  )
}

interface ScheduleAnswerProps {
  eventKind: EventKind
  candidates: ScheduleCandidate[]
  onPickCandidate: (candidate: ScheduleCandidate) => void
  onSubmit: (value: string, typed: string, interpreted: boolean) => void
}

export function ScheduleAnswer({ eventKind, candidates, onPickCandidate, onSubmit }: ScheduleAnswerProps) {
  const [mode, setMode] = useState<'sentence' | 'calendar'>('sentence')
  const [sentence, setSentence] = useState('')
  const [picked, setPicked] = useState('')
  const [pending, setPending] = useState(false)
  const [failed, setFailed] = useState(false)

  async function submitSentence() {
    const text = sentence.trim()
    if (!text || pending) return
    setPending(true)
    setFailed(false)
    try {
      const value = await interpretAnswer('scheduledAt', text, { eventKind, candidates })
      if (value) onSubmit(value, text, true)
      else setFailed(true)
    } finally {
      setPending(false)
    }
  }

  return (
    <div className="space-y-3">
      {candidates.length > 0 && (
        <div className="flex flex-wrap gap-2">
          {candidates.map((candidate) => (
            <button
              key={candidate.value}
              type="button"
              onClick={() => onPickCandidate(candidate)}
              className="rounded-full border border-gray-300 bg-white px-3.5 py-2 text-sm font-medium text-gray-700"
            >
              {candidate.label}
            </button>
          ))}
        </div>
      )}

      {mode === 'sentence' ? (
        <form
          className="flex items-center gap-2"
          onSubmit={(e) => {
            e.preventDefault()
            void submitSentence()
          }}
        >
          <input
            value={sentence}
            onChange={(e) => {
              setSentence(e.target.value)
              setFailed(false)
            }}
            placeholder="예) 내일 오후 3시"
            aria-label="일시를 문장으로 입력"
            className={inputClass}
          />
          <button type="submit" disabled={!sentence.trim() || pending} aria-label="보내기" className={primaryButton}>
            {pending ? <Loader2 className="size-5 animate-spin" aria-hidden /> : <Send className="size-5" aria-hidden />}
          </button>
        </form>
      ) : (
        <div className="flex items-center gap-2">
          <input
            type="datetime-local"
            value={picked}
            onChange={(e) => setPicked(e.target.value)}
            aria-label="일시 선택"
            className={inputClass}
          />
          <button
            type="button"
            disabled={!picked}
            onClick={() => onSubmit(picked, formatScheduledAt(picked), false)}
            aria-label="보내기"
            className={primaryButton}
          >
            <Send className="size-5" aria-hidden />
          </button>
        </div>
      )}

      {failed && (
        <p role="alert" className="text-xs text-red-600">
          날짜와 시각을 함께 알려 주세요. 예) 내일 오후 3시, 12월 6일 낮 12시 30분
        </p>
      )}

      <button
        type="button"
        onClick={() => setMode(mode === 'sentence' ? 'calendar' : 'sentence')}
        className="flex items-center gap-1 text-sm font-medium text-gray-500 underline"
      >
        <CalendarDays className="size-4" aria-hidden />
        {mode === 'sentence' ? '달력으로 선택' : '문장으로 입력'}
      </button>
    </div>
  )
}
