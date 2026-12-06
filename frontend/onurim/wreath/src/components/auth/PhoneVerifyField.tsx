'use client'

import { useEffect, useState } from 'react'
import { CheckCircle2, Loader2 } from 'lucide-react'
import { Field, inputClass } from '@/components/Field'
import { ApiError, confirmPhoneVerification, sendPhoneVerification } from '@/lib/api/wreathApi'
import { formatPhoneInput, isValidPhone } from '@/lib/format'

const CODE_SECONDS = 180

interface Props {
  phone: string
  onPhoneChange: (phone: string) => void
  /** 인증 성공 시 받은 1회용 토큰. 번호를 바꾸면 null 로 돌아간다. */
  token: string | null
  onTokenChange: (token: string | null) => void
  touched: boolean
  hint?: string
}

/** 휴대폰 번호 + 문자 인증. 인증번호 받기 → 3분 안에 입력 → 확인. */
export function PhoneVerifyField({
  phone,
  onPhoneChange,
  token,
  onTokenChange,
  touched,
  hint = '배송 완료 사진을 이 번호로 보내드려요.',
}: Props) {
  const [sentAt, setSentAt] = useState<number | null>(null)
  const [now, setNow] = useState(() => Date.now())
  const [code, setCode] = useState('')
  const [busy, setBusy] = useState<'send' | 'confirm' | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (sentAt === null || token) return
    const timer = setInterval(() => setNow(Date.now()), 1000)
    return () => clearInterval(timer)
  }, [sentAt, token])

  const phoneValid = isValidPhone(phone)
  const remaining = sentAt === null ? 0 : Math.max(0, CODE_SECONDS - Math.floor((now - sentAt) / 1000))
  const expired = sentAt !== null && remaining === 0

  function changePhone(value: string) {
    const next = formatPhoneInput(value)
    if (next === phone) return
    // 번호가 바뀌면 처음부터 다시 인증
    onPhoneChange(next)
    onTokenChange(null)
    setSentAt(null)
    setCode('')
    setError(null)
  }

  async function send() {
    if (!phoneValid || busy) return
    setBusy('send')
    setError(null)
    try {
      await sendPhoneVerification(phone)
      const at = Date.now()
      setSentAt(at)
      setNow(at)
      setCode('')
    } catch (err) {
      setError(err instanceof ApiError ? err.message : '인증번호를 보내지 못했어요. 잠시 후 다시 시도해 주세요.')
    } finally {
      setBusy(null)
    }
  }

  async function confirm() {
    if (code.length !== 6 || busy || expired) return
    setBusy('confirm')
    setError(null)
    try {
      onTokenChange(await confirmPhoneVerification(phone, code))
    } catch (err) {
      setError(err instanceof ApiError ? err.message : '인증하지 못했어요. 잠시 후 다시 시도해 주세요.')
    } finally {
      setBusy(null)
    }
  }

  const fieldError =
    touched && !phoneValid
      ? '휴대폰 번호를 확인해 주세요.'
      : touched && !token && !error
        ? '휴대폰 인증을 해 주세요.'
        : (error ?? undefined)

  return (
    <Field label="휴대폰 번호" hint={hint} error={fieldError}>
      <div className="flex gap-2">
        <input
          value={phone}
          onChange={(e) => changePhone(e.target.value)}
          inputMode="numeric"
          autoComplete="tel"
          placeholder="010-0000-0000"
          readOnly={token !== null}
          className={`${inputClass} min-w-0 flex-1 read-only:bg-gray-50`}
        />
        {token ? (
          <button
            type="button"
            onClick={() => changePhone('')}
            className="shrink-0 rounded-xl border border-gray-300 px-3 text-sm font-medium text-gray-700"
          >
            번호 변경
          </button>
        ) : (
          <button
            type="button"
            onClick={send}
            disabled={!phoneValid || busy !== null}
            className="flex shrink-0 items-center gap-1 rounded-xl bg-gray-900 px-3 text-sm font-medium text-white disabled:bg-gray-300"
          >
            {busy === 'send' && <Loader2 className="size-4 animate-spin" aria-hidden />}
            {sentAt === null ? '인증번호 받기' : '다시 받기'}
          </button>
        )}
      </div>

      {token ? (
        <p role="status" className="mt-2 flex items-center gap-1 text-sm font-medium text-brand-700">
          <CheckCircle2 className="size-4" aria-hidden />
          인증 완료
        </p>
      ) : (
        sentAt !== null && (
          <div className="mt-2 flex gap-2">
            <div className="relative min-w-0 flex-1">
              <input
                value={code}
                onChange={(e) => setCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                inputMode="numeric"
                autoComplete="one-time-code"
                placeholder="인증번호 6자리"
                aria-label="인증번호"
                className={`${inputClass} pr-14`}
              />
              <span
                aria-live="off"
                className={`absolute right-3 top-1/2 -translate-y-1/2 text-sm tabular-nums ${expired ? 'text-red-600' : 'text-brand-700'}`}
              >
                {Math.floor(remaining / 60)}:{String(remaining % 60).padStart(2, '0')}
              </span>
            </div>
            <button
              type="button"
              onClick={confirm}
              disabled={code.length !== 6 || busy !== null || expired}
              className="flex shrink-0 items-center gap-1 rounded-xl border border-gray-900 px-4 text-sm font-medium text-gray-900 disabled:border-gray-300 disabled:text-gray-400"
            >
              {busy === 'confirm' && <Loader2 className="size-4 animate-spin" aria-hidden />}
              확인
            </button>
          </div>
        )
      )}
      {!token && expired && !error && (
        <p className="mt-1 text-xs text-red-600 lg:text-sm">인증 시간이 지났어요. 인증번호를 다시 받아 주세요.</p>
      )}
    </Field>
  )
}
