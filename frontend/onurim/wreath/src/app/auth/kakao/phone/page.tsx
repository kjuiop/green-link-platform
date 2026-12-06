'use client'

import { Suspense, useState } from 'react'
import { useRouter, useSearchParams } from 'next/navigation'
import { Loader2 } from 'lucide-react'
import { StepHeader } from '@/components/Header'
import { Field, inputClass } from '@/components/Field'
import { PhoneVerifyField } from '@/components/auth/PhoneVerifyField'
import { KakaoLoginButton } from '@/components/auth/KakaoLoginButton'
import { ApiError, completeKakaoSignup } from '@/lib/api/wreathApi'
import { loginHref, safeReturnTo } from '@/lib/auth/returnTo'
import { isValidPhone } from '@/lib/format'

export default function KakaoSignupInfoPage() {
  return (
    <Suspense>
      <KakaoSignupInfoForm />
    </Suspense>
  )
}

/**
 * 카카오 가입 중 정보 확인. 카카오가 이름·휴대폰 번호를 주지 않았을 때(동의 항목 미승인·미동의) 없는 값만 받는다.
 * 이름은 입력만, 번호는 문자 인증까지 하면 가입이 끝난다. 카카오 정보(가입 대기표)는 서버 쿠키에 10분간만 있다.
 * need: 'name' | 'phone' | 'name,phone' (콜백이 붙인다, 없으면 번호만)
 */
function KakaoSignupInfoForm() {
  const router = useRouter()
  const searchParams = useSearchParams()
  const returnTo = safeReturnTo(searchParams.get('returnTo'))
  const need = (searchParams.get('need') ?? 'phone').split(',')
  const needName = need.includes('name')
  const needPhone = need.includes('phone') || !needName

  const [name, setName] = useState('')
  const [phone, setPhone] = useState('')
  const [verificationToken, setVerificationToken] = useState<string | null>(null)
  const [touched, setTouched] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [expired, setExpired] = useState(false)

  const nameValid = !needName || (name.trim() !== '' && name.trim().length <= 50)
  const phoneValid = !needPhone || (isValidPhone(phone) && verificationToken !== null)
  const canSubmit = nameValid && phoneValid

  const missing = needName && needPhone ? '이름과 휴대폰 번호를' : needName ? '이름을' : '휴대폰 번호를'

  async function submit() {
    setTouched(true)
    if (!canSubmit || submitting) return
    setSubmitting(true)
    setError(null)
    try {
      await completeKakaoSignup({
        ...(needName && { name: name.trim() }),
        ...(needPhone && { phone, verificationToken: verificationToken ?? undefined }),
      })
      router.replace(returnTo)
    } catch (err) {
      if (err instanceof ApiError && err.code === 'SHOP_MEMBER_020') setExpired(true)
      // 인증 만료면 다시 받아야 한다
      if (err instanceof ApiError && err.code === 'SHOP_PHONE_009') setVerificationToken(null)
      setError(err instanceof ApiError ? err.message : '가입하지 못했어요. 잠시 후 다시 시도해 주세요.')
      setSubmitting(false)
    }
  }

  return (
    <>
      <StepHeader title="가입 정보 확인" backHref={loginHref(returnTo)} />
      <main className="flex-1 px-5 pb-10 pt-6 lg:mx-auto lg:flex lg:w-full lg:max-w-sm lg:flex-col lg:justify-center lg:py-12">
        <p className="text-base font-semibold text-gray-900">카카오에서 {missing} 받지 못했어요.</p>
        <p className="mt-1 text-sm leading-relaxed text-gray-600">
          {needPhone
            ? '주문 안내와 배송 완료 사진을 받을 정보를 확인하면 가입이 끝나요.'
            : '보내는 분 이름으로 쓸 이름을 입력하면 가입이 끝나요.'}
        </p>

        {expired ? (
          <div className="mt-6 space-y-3">
            <p role="alert" className="text-sm text-red-600">{error}</p>
            <KakaoLoginButton label="카카오로 다시 시작하기" className="w-full" returnTo={returnTo} />
          </div>
        ) : (
          <form
            className="mt-6 space-y-4"
            noValidate
            onSubmit={(e) => {
              e.preventDefault()
              void submit()
            }}
          >
            {needName && (
              <Field label="이름" error={touched && !nameValid ? '이름을 입력해 주세요.' : undefined}>
                <input
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  autoComplete="name"
                  placeholder="이름"
                  maxLength={50}
                  className={inputClass}
                />
              </Field>
            )}
            {needPhone && (
              <PhoneVerifyField
                phone={phone}
                onPhoneChange={setPhone}
                token={verificationToken}
                onTokenChange={setVerificationToken}
                touched={touched}
              />
            )}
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
              가입 완료
            </button>
          </form>
        )}
      </main>
    </>
  )
}
