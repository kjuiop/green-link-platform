'use client'

import { Suspense, useState } from 'react'
import { useRouter, useSearchParams } from 'next/navigation'
import { Loader2 } from 'lucide-react'
import { StepHeader } from '@/components/Header'
import { PhoneVerifyField } from '@/components/auth/PhoneVerifyField'
import { KakaoLoginButton } from '@/components/auth/KakaoLoginButton'
import { ApiError, completeKakaoSignup } from '@/lib/api/wreathApi'
import { loginHref, safeReturnTo } from '@/lib/auth/returnTo'
import { isValidPhone } from '@/lib/format'

export default function KakaoPhonePage() {
  return (
    <Suspense>
      <KakaoPhoneForm />
    </Suspense>
  )
}

/**
 * 카카오 가입 중 휴대폰 번호 확인. 카카오가 번호를 주지 않았을 때(전화번호 동의 항목 미승인·미동의) 이 화면에서
 * 번호를 문자로 인증하면 가입이 끝난다. 카카오 정보(가입 대기표)는 서버 쿠키에 10분간만 있다.
 */
function KakaoPhoneForm() {
  const router = useRouter()
  const returnTo = safeReturnTo(useSearchParams().get('returnTo'))
  const [phone, setPhone] = useState('')
  const [verificationToken, setVerificationToken] = useState<string | null>(null)
  const [touched, setTouched] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [expired, setExpired] = useState(false)

  const canSubmit = isValidPhone(phone) && verificationToken !== null

  async function submit() {
    setTouched(true)
    if (!canSubmit || submitting || !verificationToken) return
    setSubmitting(true)
    setError(null)
    try {
      await completeKakaoSignup(phone, verificationToken)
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
      <StepHeader title="휴대폰 번호 확인" backHref={loginHref(returnTo)} />
      <main className="flex-1 px-5 pb-10 pt-6 lg:mx-auto lg:flex lg:w-full lg:max-w-sm lg:flex-col lg:justify-center lg:py-12">
        <p className="text-base font-semibold text-gray-900">카카오에서 휴대폰 번호를 받지 못했어요.</p>
        <p className="mt-1 text-sm leading-relaxed text-gray-600">
          주문 안내와 배송 완료 사진을 받을 번호를 확인하면 가입이 끝나요.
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
            <PhoneVerifyField
              phone={phone}
              onPhoneChange={setPhone}
              token={verificationToken}
              onTokenChange={setVerificationToken}
              touched={touched}
            />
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
