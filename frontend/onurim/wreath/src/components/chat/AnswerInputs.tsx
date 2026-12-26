'use client'

import Link from 'next/link'
import { useEffect, useState } from 'react'
import { CalendarDays, Loader2, MapPin, Send } from 'lucide-react'
import { KakaoLoginButton } from '@/components/auth/KakaoLoginButton'
import { PrivacyLink } from '@/components/layout/LegalFooter'
import { Chips, inputClass } from '@/components/Field'
import { RegionPicker } from '@/components/RegionPicker'
import { interpretAnswer, searchPlaces } from '@/lib/api/wreathApi'
import { EVENT_KINDS } from '@/lib/event'
import { NOTICE_ACK_LABEL } from '@/lib/privacyNotice'
import { formatPhoneInput, formatScheduledAt, isValidPhone, scheduleCandidateText } from '@/lib/format'
import type { EventKind, PlaceOption, ScheduleCandidate } from '@/types/wreath'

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

/** 로그인하면 채팅으로 돌아오고, 채팅이 회원 정보로 보내는 분을 채운다 */
export function LoginAnswer({ onGuest }: { onGuest: () => void }) {
  return (
    <div className="space-y-2">
      <KakaoLoginButton returnTo="/chat" label="카카오로 간편 로그인" className="w-full" />
      <Link
        href="/login?returnTo=%2Fchat"
        className="flex w-full items-center justify-center rounded-xl border border-gray-300 py-3 text-sm font-medium text-gray-700"
      >
        아이디로 로그인
      </Link>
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
    <div className="space-y-2">
      <p className="text-right text-xs">
        <PrivacyLink />
      </p>
      <button
        type="button"
        onClick={onAck}
        className="w-full rounded-xl bg-gray-900 py-3 text-sm font-semibold text-white"
      >
        {NOTICE_ACK_LABEL}
      </button>
    </div>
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

/**
 * 장소 이름으로 찾은 주소 후보를 보여 주고, 고르면 주소·지역을 채운다.
 * 검색을 기다리지 않도록 지역 선택은 처음부터 함께 보여 준다(후보가 없거나 틀리면 그대로 고르면 된다).
 */
export function PlaceAnswer({
  venueName,
  onPick,
  onRegion,
}: {
  venueName: string
  onPick: (place: PlaceOption) => void
  onRegion: (sido: string, sigungu: string) => void
}) {
  const [places, setPlaces] = useState<PlaceOption[] | null>(null)

  useEffect(() => {
    let alive = true
    searchPlaces(venueName).then((found) => {
      if (alive) setPlaces(found)
    })
    return () => {
      alive = false
    }
  }, [venueName])

  return (
    <div className="space-y-3">
      {places === null && (
        <p className="flex items-center gap-1.5 text-xs text-gray-500">
          <Loader2 className="h-3.5 w-3.5 animate-spin" />
          장소를 찾고 있어요
        </p>
      )}
      {places && places.length > 0 && (
        <div className="space-y-2">
          <p className="text-xs font-medium text-gray-600">이 장소인가요?</p>
          {places.map((place) => (
            <button
              key={`${place.name}-${place.address}`}
              type="button"
              onClick={() => onPick(place)}
              className="flex w-full items-start gap-2 rounded-xl border border-gray-200 bg-white p-3 text-left hover:border-brand-500"
            >
              <MapPin className="mt-0.5 h-4 w-4 shrink-0 text-brand-600" />
              <span className="min-w-0">
                <span className="block text-sm font-semibold text-gray-900">{place.name}</span>
                <span className="block text-xs text-gray-500">{place.roadAddress || place.address}</span>
              </span>
            </button>
          ))}
          <p className="pt-1 text-xs text-gray-500">목록에 없으면 지역을 직접 골라 주세요.</p>
        </div>
      )}
      <RegionAnswer onSubmit={onRegion} />
    </div>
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
              {scheduleCandidateText(candidate)}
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
