'use client'

import { Suspense, useState } from 'react'
import Link from 'next/link'
import { useSearchParams } from 'next/navigation'
import { CheckCircle2, Loader2 } from 'lucide-react'
import { StepHeader } from '@/components/Header'
import { Field, inputClass } from '@/components/Field'
import { PhoneVerifyField } from '@/components/auth/PhoneVerifyField'
import { ApiError, resetPassword } from '@/lib/api/wreathApi'
import { PASSWORD_RULE, isValidPassword } from '@/lib/auth/credentials'
import { safeReturnTo } from '@/lib/auth/returnTo'
import { isValidPhone } from '@/lib/format'

export default function FindAccountPage() {
  return (
    <Suspense>
      <FindAccountForm />
    </Suspense>
  )
}

/** 휴대폰 인증으로 아이디를 확인하고 비밀번호를 새로 정한다(인증 토큰은 한 번만 쓰여 한 번에 처리). */
function FindAccountForm() {
  const returnTo = safeReturnTo(useSearchParams().get('returnTo'))
  const loginHref = returnTo === '/' ? '/login' : `/login?returnTo=${encodeURIComponent(returnTo)}`
  const [phone, setPhone] = useState('')
  const [verificationToken, setVerificationToken] = useState<string | null>(null)
  const [password, setPassword] = useState('')
  const [passwordConfirm, setPasswordConfirm] = useState('')
  const [touched, setTouched] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [doneLoginId, setDoneLoginId] = useState<string | null>(null)

  const passwordValid = isValidPassword(password)
  const passwordConfirmed = passwordConfirm !== '' && passwordConfirm === password

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    setTouched(true)
    if (submitting || !isValidPhone(phone) || !verificationToken || !passwordValid || !passwordConfirmed) return
    setSubmitting(true)
    setError(null)
    try {
      setDoneLoginId(await resetPassword(phone, verificationToken, password))
    } catch (err) {
      // 인증 토큰이 만료·소진됐으면 다시 인증받게 한다
      if (err instanceof ApiError && err.code === 'SHOP_PHONE_009') setVerificationToken(null)
      setError(err instanceof ApiError ? err.message : '비밀번호를 바꾸지 못했어요. 잠시 후 다시 시도해 주세요.')
    } finally {
      setSubmitting(false)
    }
  }

  if (doneLoginId) {
    return (
      <>
        <StepHeader title="아이디·비밀번호 찾기" backHref={loginHref} />
        <main className="flex flex-1 flex-col items-center gap-3 px-5 py-14 text-center lg:mx-auto lg:w-full lg:max-w-sm">
          <CheckCircle2 className="size-12 text-brand-600" aria-hidden />
          <h1 className="text-lg font-bold">비밀번호를 바꿨어요</h1>
          <p className="text-sm text-gray-600">
            아이디 <strong className="text-gray-900">{doneLoginId}</strong>
            <br />새 비밀번호로 로그인해 주세요.
            <br />다른 기기의 로그인도 끊겼어요.
          </p>
          <Link
            href={loginHref}
            className="mt-4 w-full rounded-xl bg-brand-600 py-3.5 text-center text-base font-semibold text-white"
          >
            로그인하기
          </Link>
        </main>
      </>
    )
  }

  return (
    <>
      <StepHeader title="아이디·비밀번호 찾기" backHref={loginHref} />
      <main className="flex-1 px-5 pb-10 pt-6 lg:mx-auto lg:flex lg:w-full lg:max-w-sm lg:flex-col lg:justify-center lg:py-12">
        <p className="mb-6 text-sm text-gray-600">
          가입한 휴대폰 번호로 인증하면 아이디를 알려 드리고 비밀번호를 새로 정할 수 있어요.
        </p>
        <form onSubmit={submit} className="space-y-4" noValidate>
          <PhoneVerifyField
            phone={phone}
            onPhoneChange={setPhone}
            token={verificationToken}
            onTokenChange={setVerificationToken}
            touched={touched}
            hint="가입할 때 인증한 번호를 입력해 주세요."
          />
          <Field
            label="새 비밀번호"
            hint={PASSWORD_RULE}
            error={touched && !passwordValid ? `비밀번호는 ${PASSWORD_RULE}로 입력해 주세요.` : undefined}
          >
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete="new-password"
              placeholder="새 비밀번호"
              className={inputClass}
            />
          </Field>
          <Field
            label="새 비밀번호 확인"
            error={touched && !passwordConfirmed ? '비밀번호가 같지 않아요.' : undefined}
          >
            <input
              type="password"
              value={passwordConfirm}
              onChange={(e) => setPasswordConfirm(e.target.value)}
              autoComplete="new-password"
              placeholder="새 비밀번호 확인"
              className={inputClass}
            />
          </Field>
          {error && (
            <p role="alert" className="text-sm text-red-600">
              {error}
            </p>
          )}
          <button
            type="submit"
            disabled={submitting}
            className="flex w-full items-center justify-center gap-2 rounded-xl bg-brand-600 py-3.5 text-base font-semibold text-white disabled:bg-gray-300"
          >
            {submitting && <Loader2 className="size-5 animate-spin" aria-hidden />}
            비밀번호 바꾸기
          </button>
        </form>
      </main>
    </>
  )
}
