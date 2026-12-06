'use client'

import { useState } from 'react'
import Link from 'next/link'
import { CheckCircle2, Loader2 } from 'lucide-react'
import { StepHeader } from '@/components/Header'
import { Field, inputClass } from '@/components/Field'
import {
  OptionalProfileFields,
  profileOfMember,
  toProfilePayload,
  type OptionalProfile,
} from '@/components/auth/OptionalProfileFields'
import { PhoneVerifyField } from '@/components/auth/PhoneVerifyField'
import { ApiError, changePassword, changePhone, updateMe, withdrawMember } from '@/lib/api/wreathApi'
import { useMember } from '@/lib/auth/authStore'
import { PASSWORD_RULE, isValidPassword } from '@/lib/auth/credentials'
import { useHydrated } from '@/lib/draft/draftStore'
import { BRAND_NAME } from '@/lib/brand'
import type { Member } from '@/types/wreath'

const primaryButton =
  'flex w-full items-center justify-center gap-2 rounded-xl bg-brand-600 py-3.5 text-base font-semibold text-white disabled:bg-gray-300'

function errorMessage(err: unknown, fallback: string): string {
  return err instanceof ApiError ? err.message : fallback
}

function formatDate(iso: string): string {
  const d = new Date(iso)
  return `${d.getFullYear()}년 ${d.getMonth() + 1}월 ${d.getDate()}일`
}

/** 내 정보: 이름·선택 정보·광고 수신 수정, 휴대폰 번호·비밀번호 변경, 회원 탈퇴 */
export default function AccountPage() {
  const hydrated = useHydrated()
  const member = useMember()
  const [withdrawn, setWithdrawn] = useState(false)

  if (withdrawn) {
    return (
      <>
        <StepHeader title="내 정보" backHref="/" />
        <main className="flex flex-1 flex-col items-center gap-3 px-5 py-14 text-center lg:mx-auto lg:w-full lg:max-w-md">
          <CheckCircle2 className="size-12 text-brand-600" aria-hidden />
          <h1 className="text-lg font-bold">탈퇴했어요</h1>
          <p className="text-sm text-gray-600">그동안 이용해 주셔서 감사해요. 주문 내역은 주문번호와 휴대폰 번호로 조회할 수 있어요.</p>
          <Link href="/" className="mt-4 w-full rounded-xl bg-brand-600 py-3.5 text-center text-base font-semibold text-white">
            처음으로
          </Link>
        </main>
      </>
    )
  }

  return (
    <>
      <StepHeader title="내 정보" backHref="/" />
      <main className="flex-1 space-y-10 px-5 pb-12 pt-6 lg:mx-auto lg:w-full lg:max-w-md lg:pt-12">
        {!hydrated ? (
          <div className="flex justify-center py-20 text-gray-400">
            <Loader2 className="size-6 animate-spin" aria-label="불러오는 중" />
          </div>
        ) : !member ? (
          <div className="py-16 text-center">
            <p className="text-sm text-gray-600">로그인하면 내 정보를 볼 수 있어요.</p>
            <Link href="/login?returnTo=%2Faccount" className="mt-3 inline-block text-sm font-semibold text-brand-700 underline">
              로그인하기
            </Link>
          </div>
        ) : (
          <>
            {/* 회원이 바뀌면(다른 계정 로그인) 입력 상태를 새로 만든다 */}
            <ProfileSection key={`profile-${member.id}`} member={member} />
            <PhoneSection key={`phone-${member.id}`} member={member} />
            {member.hasPassword !== false && <PasswordSection key={`password-${member.id}`} />}
            <WithdrawSection key={`withdraw-${member.id}`} member={member} onDone={() => setWithdrawn(true)} />
          </>
        )}
      </main>
    </>
  )
}

function ProfileSection({ member }: { member: Member }) {
  const [name, setName] = useState(member.name)
  const [optionalAgreed, setOptionalAgreed] = useState(!!member.optionalAgreed)
  const [profile, setProfile] = useState<OptionalProfile>(() => profileOfMember(member))
  const [marketingAgreed, setMarketingAgreed] = useState(!!member.marketingAgreed)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)

  const nameValid = name.trim() !== '' && name.trim().length <= 50

  async function save(e: React.FormEvent) {
    e.preventDefault()
    if (!nameValid || saving) return
    setSaving(true)
    setError(null)
    setNotice(null)
    const marketingChanged = marketingAgreed !== !!member.marketingAgreed
    try {
      const saved = await updateMe({
        name: name.trim(),
        optionalAgreed,
        ...(optionalAgreed && toProfilePayload(profile)),
        marketingAgreed,
      })
      // 광고 수신 동의·철회는 처리 결과를 알린다(정보통신망법)
      const today = formatDate(saved.marketingAgreedAt ?? new Date().toISOString())
      setNotice(
        marketingChanged
          ? `저장했어요. ${today} ${BRAND_NAME} 광고성 정보 수신 ${saved.marketingAgreed ? '동의' : '거부'}가 처리됐어요.`
          : '저장했어요.',
      )
    } catch (err) {
      setError(errorMessage(err, '저장하지 못했어요. 잠시 후 다시 시도해 주세요.'))
    } finally {
      setSaving(false)
    }
  }

  return (
    <form onSubmit={save} className="space-y-4" noValidate>
      <h2 className="text-base font-semibold text-gray-900">기본 정보</h2>
      {member.hasPassword !== false && (
        <Field label="아이디">
          <input value={member.nickname} readOnly className={`${inputClass} bg-gray-50`} />
        </Field>
      )}
      <Field label="이름" error={!nameValid ? '이름을 입력해 주세요.' : undefined}>
        <input value={name} onChange={(e) => setName(e.target.value)} autoComplete="name" className={inputClass} />
      </Field>

      <div className="pt-4">
        <h2 className="text-base font-semibold text-gray-900">선택 정보</h2>
        <label className="mt-2 flex items-start gap-2 text-sm text-gray-700">
          <input
            type="checkbox"
            checked={optionalAgreed}
            onChange={(e) => setOptionalAgreed(e.target.checked)}
            className="mt-0.5 size-4 accent-brand-600"
          />
          <span>
            선택 정보 수집·이용에 동의해요
            <span className="block text-xs text-gray-500">동의를 거두고 저장하면 입력한 선택 정보를 지워요.</span>
          </span>
        </label>
      </div>
      <OptionalProfileFields value={profile} onChange={setProfile} disabled={!optionalAgreed} />

      <div className="pt-4">
        <h2 className="text-base font-semibold text-gray-900">광고성 정보 수신</h2>
        <label className="mt-2 flex items-start gap-2 text-sm text-gray-700">
          <input
            type="checkbox"
            checked={marketingAgreed}
            onChange={(e) => setMarketingAgreed(e.target.checked)}
            className="mt-0.5 size-4 accent-brand-600"
          />
          <span>
            혜택·이벤트 소식을 받을래요
            {member.marketingAgreed && member.marketingAgreedAt && (
              <span className="block text-xs text-gray-500">{formatDate(member.marketingAgreedAt)}에 동의했어요.</span>
            )}
          </span>
        </label>
      </div>

      {error && (
        <p role="alert" className="text-sm text-red-600">
          {error}
        </p>
      )}
      {notice && (
        <p role="status" className="text-sm text-brand-700">
          {notice}
        </p>
      )}
      <button type="submit" disabled={saving || !nameValid} className={primaryButton}>
        {saving && <Loader2 className="size-5 animate-spin" aria-hidden />}
        저장
      </button>
    </form>
  )
}

function formatPhone(digits: string | null | undefined): string {
  const m = digits?.match(/^(\d{3})(\d{3,4})(\d{4})$/)
  return m ? `${m[1]}-${m[2]}-${m[3]}` : (digits ?? '')
}

function PhoneSection({ member }: { member: Member }) {
  const [open, setOpen] = useState(false)
  const [phone, setPhone] = useState('')
  const [token, setToken] = useState<string | null>(null)
  const [password, setPassword] = useState('')
  const [touched, setTouched] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [done, setDone] = useState(false)
  const needsPassword = member.hasPassword !== false

  function reset() {
    setPhone('')
    setToken(null)
    setPassword('')
    setTouched(false)
    setError(null)
  }

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    setTouched(true)
    if (!token || (needsPassword && !password) || saving) return
    setSaving(true)
    setError(null)
    try {
      await changePhone(phone, token, needsPassword ? password : null)
      reset()
      setOpen(false)
      setDone(true)
    } catch (err) {
      setError(errorMessage(err, '휴대폰 번호를 바꾸지 못했어요. 잠시 후 다시 시도해 주세요.'))
    } finally {
      setSaving(false)
    }
  }

  return (
    <section className="space-y-4 border-t border-gray-100 pt-8">
      <h2 className="text-base font-semibold text-gray-900">휴대폰 번호</h2>
      <div className="flex items-center gap-2">
        <input value={formatPhone(member.phone)} readOnly aria-label="지금 휴대폰 번호" className={`${inputClass} bg-gray-50`} />
        {!open && (
          <button
            type="button"
            onClick={() => {
              setOpen(true)
              setDone(false)
            }}
            className="shrink-0 rounded-xl border border-gray-300 px-4 py-3 text-sm font-semibold text-gray-700"
          >
            변경
          </button>
        )}
      </div>
      {done && (
        <p role="status" className="text-sm text-brand-700">
          휴대폰 번호를 바꿨어요. 다른 기기에서는 로그아웃돼요.
        </p>
      )}
      {open && (
        <form onSubmit={submit} className="space-y-4" noValidate>
          <PhoneVerifyField
            phone={phone}
            onPhoneChange={setPhone}
            token={token}
            onTokenChange={setToken}
            touched={touched}
            hint="새 번호로 인증해 주세요. 이 번호로 한 비회원 주문은 내 주문으로 합쳐져요."
          />
          {needsPassword && (
            <Field label="현재 비밀번호" error={touched && !password ? '현재 비밀번호를 입력해 주세요.' : undefined}>
              <input
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                autoComplete="current-password"
                className={inputClass}
              />
            </Field>
          )}
          <p className="text-xs text-gray-500">번호를 바꾸면 다른 기기에서는 로그아웃돼요.</p>
          {error && (
            <p role="alert" className="text-sm text-red-600">
              {error}
            </p>
          )}
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => {
                reset()
                setOpen(false)
              }}
              className="flex-1 rounded-xl border border-gray-300 py-3.5 text-base font-semibold text-gray-700"
            >
              취소
            </button>
            <button type="submit" disabled={saving} className={`${primaryButton} flex-1`}>
              {saving && <Loader2 className="size-5 animate-spin" aria-hidden />}
              번호 바꾸기
            </button>
          </div>
        </form>
      )}
    </section>
  )
}

function PasswordSection() {
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [confirm, setConfirm] = useState('')
  const [touched, setTouched] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [done, setDone] = useState(false)

  const nextValid = isValidPassword(next)
  const confirmed = confirm !== '' && confirm === next

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    setTouched(true)
    if (!current || !nextValid || !confirmed || saving) return
    setSaving(true)
    setError(null)
    setDone(false)
    try {
      await changePassword(current, next)
      setCurrent('')
      setNext('')
      setConfirm('')
      setTouched(false)
      setDone(true)
    } catch (err) {
      setError(errorMessage(err, '비밀번호를 바꾸지 못했어요. 잠시 후 다시 시도해 주세요.'))
    } finally {
      setSaving(false)
    }
  }

  return (
    <form onSubmit={submit} className="space-y-4 border-t border-gray-100 pt-8" noValidate>
      <h2 className="text-base font-semibold text-gray-900">비밀번호 변경</h2>
      <Field label="현재 비밀번호" error={touched && !current ? '현재 비밀번호를 입력해 주세요.' : undefined}>
        <input
          type="password"
          value={current}
          onChange={(e) => setCurrent(e.target.value)}
          autoComplete="current-password"
          className={inputClass}
        />
      </Field>
      <Field
        label="새 비밀번호"
        hint={PASSWORD_RULE}
        error={touched && !nextValid ? `비밀번호는 ${PASSWORD_RULE}로 입력해 주세요.` : undefined}
      >
        <input type="password" value={next} onChange={(e) => setNext(e.target.value)} autoComplete="new-password" className={inputClass} />
      </Field>
      <Field label="새 비밀번호 확인" error={touched && !confirmed ? '비밀번호가 같지 않아요.' : undefined}>
        <input
          type="password"
          value={confirm}
          onChange={(e) => setConfirm(e.target.value)}
          autoComplete="new-password"
          className={inputClass}
        />
      </Field>
      {error && (
        <p role="alert" className="text-sm text-red-600">
          {error}
        </p>
      )}
      {done && (
        <p role="status" className="text-sm text-brand-700">
          비밀번호를 바꿨어요. 다른 기기에서는 로그아웃돼요.
        </p>
      )}
      <button type="submit" disabled={saving} className={primaryButton}>
        {saving && <Loader2 className="size-5 animate-spin" aria-hidden />}
        비밀번호 바꾸기
      </button>
    </form>
  )
}

function WithdrawSection({ member, onDone }: { member: Member; onDone: () => void }) {
  const [open, setOpen] = useState(false)
  const [password, setPassword] = useState('')
  const [agreed, setAgreed] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const needsPassword = member.hasPassword !== false

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    if (!agreed || busy || (needsPassword && !password)) return
    setBusy(true)
    setError(null)
    try {
      await withdrawMember(needsPassword ? password : null)
      onDone()
    } catch (err) {
      setError(errorMessage(err, '탈퇴하지 못했어요. 잠시 후 다시 시도해 주세요.'))
      setBusy(false)
    }
  }

  if (!open) {
    return (
      <div className="border-t border-gray-100 pt-8 text-center">
        <button type="button" onClick={() => setOpen(true)} className="text-sm text-gray-500 underline">
          회원 탈퇴
        </button>
      </div>
    )
  }

  return (
    <form onSubmit={submit} className="space-y-4 border-t border-gray-100 pt-8" noValidate>
      <h2 className="text-base font-semibold text-gray-900">회원 탈퇴</h2>
      <ul className="list-disc space-y-1 rounded-xl bg-gray-50 p-4 pl-8 text-sm text-gray-700">
        <li>아이디·비밀번호, 동의 기록, 선택 정보를 바로 지워요.</li>
        <li>남은 포인트와 적립 예정 포인트는 사라지고 되살릴 수 없어요.</li>
        <li>주문 기록은 전자상거래법에 따라 정해진 기간 동안 보관하고, 주문번호와 휴대폰 번호로 조회할 수 있어요.</li>
        <li>같은 휴대폰 번호로 다시 가입하면 이전 주문을 다시 볼 수 있어요.</li>
      </ul>
      {needsPassword && (
        <Field label="비밀번호 확인">
          <input
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            autoComplete="current-password"
            className={inputClass}
          />
        </Field>
      )}
      <label className="flex items-center gap-2 text-sm text-gray-700">
        <input type="checkbox" checked={agreed} onChange={(e) => setAgreed(e.target.checked)} className="size-4 accent-brand-600" />
        안내를 확인했고 탈퇴할게요
      </label>
      {error && (
        <p role="alert" className="text-sm text-red-600">
          {error}
        </p>
      )}
      <div className="flex gap-2">
        <button
          type="button"
          onClick={() => setOpen(false)}
          className="flex-1 rounded-xl border border-gray-300 py-3.5 text-base font-semibold text-gray-700"
        >
          취소
        </button>
        <button
          type="submit"
          disabled={!agreed || busy || (needsPassword && !password)}
          className="flex flex-1 items-center justify-center gap-2 rounded-xl bg-red-600 py-3.5 text-base font-semibold text-white disabled:bg-gray-300"
        >
          {busy && <Loader2 className="size-5 animate-spin" aria-hidden />}
          탈퇴하기
        </button>
      </div>
    </form>
  )
}
