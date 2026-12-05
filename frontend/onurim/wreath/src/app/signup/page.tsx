'use client'

import { Suspense, useEffect, useState } from 'react'
import Link from 'next/link'
import { useRouter, useSearchParams } from 'next/navigation'
import { Loader2 } from 'lucide-react'
import { StepHeader } from '@/components/Header'
import { BottomBar } from '@/components/BottomBar'
import { Chips, Field, inputClass } from '@/components/Field'
import { NO_AGREEMENTS, SignupAgreements, hasRequiredAgreements, type Agreements } from '@/components/auth/SignupAgreements'
import { authStore } from '@/lib/auth/authStore'
import { ApiError, signup } from '@/lib/api/wreathApi'
import { PRIVACY_VERSION, TERMS_VERSION } from '@/lib/legal'
import { LOGIN_ID_RULE, PASSWORD_RULE, isValidLoginId, isValidPassword } from '@/lib/auth/credentials'
import { loginHref, safeReturnTo } from '@/lib/auth/returnTo'
import { isValidPhone } from '@/lib/format'
import { PhoneVerifyField } from '@/components/auth/PhoneVerifyField'
import type { Gender } from '@/types/wreath'

const GENDERS: { value: Gender | ''; label: string }[] = [
  { value: '', label: '선택 안 함' },
  { value: 'FEMALE', label: '여성' },
  { value: 'MALE', label: '남성' },
]
const AGE_RANGES = ['10대', '20대', '30대', '40대', '50대', '60대', '70대 이상']
const MONTHS = Array.from({ length: 12 }, (_, i) => String(i + 1).padStart(2, '0'))
// 윤년 생일(2월 29일)도 고를 수 있게 2월은 29일까지
const DAYS_IN_MONTH = [31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31]

function daysOf(month: string): string[] {
  const count = month ? DAYS_IN_MONTH[Number(month) - 1] : 31
  return Array.from({ length: count }, (_, i) => String(i + 1).padStart(2, '0'))
}
const THIS_YEAR = new Date().getFullYear()
const YEARS = Array.from({ length: 90 }, (_, i) => String(THIS_YEAR - 14 - i))

type Optional = { gender: Gender | ''; ageRange: string; birthMonth: string; birthDay: string; birthyear: string }
const EMPTY_OPTIONAL: Optional = { gender: '', ageRange: '', birthMonth: '', birthDay: '', birthyear: '' }

export default function SignupPage() {
  return (
    <Suspense>
      <SignupForm />
    </Suspense>
  )
}

/**
 * 일반 회원가입: 계정(아이디·비밀번호), 필수(이름·휴대폰), 선택(성별·연령대·생일·출생연도) 정보와 동의를 받는다.
 * 카카오 간편로그인은 이 화면 없이 카카오 동의만으로 가입된다.
 * 휴대폰 인증 후 shop-api 에 가입하고, 성공하면 바로 로그인된다(회원 토큰은 httpOnly 쿠키).
 */
function SignupForm() {
  const router = useRouter()
  const returnTo = safeReturnTo(useSearchParams().get('returnTo'))
  const [loginId, setLoginId] = useState('')
  const [password, setPassword] = useState('')
  const [passwordConfirm, setPasswordConfirm] = useState('')
  const [name, setName] = useState('')
  const [phone, setPhone] = useState('')
  // 휴대폰 인증 토큰. 서버 가입 연동(#1002)에서 가입 요청에 함께 보낸다
  const [verificationToken, setVerificationToken] = useState<string | null>(null)
  const [optional, setOptional] = useState<Optional>(EMPTY_OPTIONAL)
  const [agreements, setAgreements] = useState<Agreements>(NO_AGREEMENTS)
  const [touched, setTouched] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)

  // 이미 로그인했으면 가입하지 않고 돌아갈 화면으로
  useEffect(() => {
    if (authStore.getSnapshot()) router.replace(returnTo)
  }, [router, returnTo])

  const loginIdValid = isValidLoginId(loginId)
  const passwordValid = isValidPassword(password)
  const passwordConfirmed = passwordConfirm !== '' && passwordConfirm === password
  const nameValid = name.trim() !== ''
  const phoneValid = isValidPhone(phone) && verificationToken !== null
  const canSubmit =
    loginIdValid && passwordValid && passwordConfirmed && nameValid && phoneValid && hasRequiredAgreements(agreements)

  function changeAgreements(next: Agreements) {
    // 선택 정보 동의를 거두면 입력한 선택 정보도 지운다
    if (!next.optional) setOptional(EMPTY_OPTIONAL)
    setAgreements(next)
  }

  function updateOptional(patch: Partial<Optional>) {
    setOptional((current) => {
      const next = { ...current, ...patch }
      // 월을 바꿔 일이 그 달에 없으면(4월 31일 등) 일을 비운다
      if (next.birthDay && !daysOf(next.birthMonth).includes(next.birthDay)) next.birthDay = ''
      return next
    })
  }

  async function submit() {
    setTouched(true)
    if (!canSubmit || submitting || !verificationToken) return
    const birthday = optional.birthMonth && optional.birthDay ? `${optional.birthMonth}${optional.birthDay}` : undefined
    setSubmitting(true)
    setError(null)
    try {
      await signup({
        loginId,
        password,
        name: name.trim(),
        phone,
        verificationToken,
        age14Agreed: agreements.age14,
        termsAgreed: agreements.terms,
        privacyAgreed: agreements.privacy,
        optionalAgreed: agreements.optional,
        marketingAgreed: agreements.marketing,
        termsVersion: TERMS_VERSION,
        privacyVersion: PRIVACY_VERSION,
        ...(agreements.optional && {
          gender: optional.gender || undefined,
          ageRange: optional.ageRange || undefined,
          birthday,
          birthyear: optional.birthyear || undefined,
        }),
      })
      router.replace(returnTo)
    } catch (err) {
      // 인증 토큰은 가입 실패(아이디 중복 등)에는 그대로 남고, 인증 만료면 다시 받아야 한다
      if (err instanceof ApiError && err.code === 'SHOP_PHONE_009') setVerificationToken(null)
      setError(err instanceof ApiError ? err.message : '가입하지 못했어요. 잠시 후 다시 시도해 주세요.')
      setSubmitting(false)
    }
  }

  const optionalDisabled = !agreements.optional

  return (
    <>
      <StepHeader title="회원가입" backHref="/" />
      <main className="flex-1 space-y-6 px-5 pb-6 pt-4">
        <p className="text-sm text-gray-600 lg:text-base">
          이름과 휴대폰 번호는 주문할 때 보내는 분 정보로 자동으로 채워 드려요.
        </p>

        <section className="space-y-4">
          <h2 className="text-base font-semibold text-gray-900">계정</h2>
          <Field
            label="아이디"
            hint={LOGIN_ID_RULE}
            error={touched && !loginIdValid ? `아이디는 ${LOGIN_ID_RULE}로 입력해 주세요.` : undefined}
          >
            <input
              value={loginId}
              onChange={(e) => setLoginId(e.target.value.trim())}
              autoComplete="username"
              autoCapitalize="none"
              placeholder="아이디"
              className={inputClass}
            />
          </Field>
          <Field
            label="비밀번호"
            hint={PASSWORD_RULE}
            error={touched && !passwordValid ? `비밀번호는 ${PASSWORD_RULE}로 입력해 주세요.` : undefined}
          >
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete="new-password"
              placeholder="비밀번호"
              className={inputClass}
            />
          </Field>
          <Field
            label="비밀번호 확인"
            error={touched && !passwordConfirmed ? '비밀번호가 같지 않아요.' : undefined}
          >
            <input
              type="password"
              value={passwordConfirm}
              onChange={(e) => setPasswordConfirm(e.target.value)}
              autoComplete="new-password"
              placeholder="비밀번호 확인"
              className={inputClass}
            />
          </Field>
        </section>

        <section className="space-y-4">
          <h2 className="text-base font-semibold text-gray-900">필수 정보</h2>
          <Field label="이름" error={touched && !nameValid ? '이름을 입력해 주세요.' : undefined}>
            <input
              value={name}
              onChange={(e) => setName(e.target.value)}
              autoComplete="name"
              placeholder="이름"
              className={inputClass}
            />
          </Field>
          <PhoneVerifyField
            phone={phone}
            onPhoneChange={setPhone}
            token={verificationToken}
            onTokenChange={setVerificationToken}
            touched={touched}
          />
        </section>

        <section className="space-y-4">
          <div>
            <h2 className="text-base font-semibold text-gray-900">선택 정보</h2>
            <p className="mt-1 text-xs text-gray-500 lg:text-sm">
              {optionalDisabled
                ? '아래 선택 정보 수집·이용에 동의하면 입력할 수 있어요. 입력하지 않아도 가입할 수 있어요.'
                : '맞춤 상품 추천과 생일 혜택 안내에 쓰여요.'}
            </p>
          </div>
          <fieldset disabled={optionalDisabled} className={`space-y-4 ${optionalDisabled ? 'opacity-50' : ''}`}>
            <Field label="성별">
              <Chips label="성별" options={GENDERS} value={optional.gender} onChange={(gender) => updateOptional({ gender })} />
            </Field>
            <Field label="연령대">
              <select
                value={optional.ageRange}
                onChange={(e) => updateOptional({ ageRange: e.target.value })}
                className={inputClass}
              >
                <option value="">선택 안 함</option>
                {AGE_RANGES.map((range) => (
                  <option key={range} value={range}>
                    {range}
                  </option>
                ))}
              </select>
            </Field>
            <Field label="생일">
              <div className="flex gap-2">
                <select
                  aria-label="생일 월"
                  value={optional.birthMonth}
                  onChange={(e) => updateOptional({ birthMonth: e.target.value })}
                  className={inputClass}
                >
                  <option value="">월</option>
                  {MONTHS.map((month) => (
                    <option key={month} value={month}>
                      {Number(month)}월
                    </option>
                  ))}
                </select>
                <select
                  aria-label="생일 일"
                  value={optional.birthDay}
                  onChange={(e) => updateOptional({ birthDay: e.target.value })}
                  className={inputClass}
                >
                  <option value="">일</option>
                  {daysOf(optional.birthMonth).map((day) => (
                    <option key={day} value={day}>
                      {Number(day)}일
                    </option>
                  ))}
                </select>
              </div>
            </Field>
            <Field label="출생연도">
              <select
                value={optional.birthyear}
                onChange={(e) => updateOptional({ birthyear: e.target.value })}
                className={inputClass}
              >
                <option value="">선택 안 함</option>
                {YEARS.map((year) => (
                  <option key={year} value={year}>
                    {year}년
                  </option>
                ))}
              </select>
            </Field>
          </fieldset>
        </section>

        <section className="space-y-2">
          <h2 className="text-base font-semibold text-gray-900">약관 동의</h2>
          <SignupAgreements value={agreements} onChange={changeAgreements} />
          {touched && !hasRequiredAgreements(agreements) && (
            <p role="alert" className="text-xs text-red-600">
              필수 항목에 동의해 주세요.
            </p>
          )}
        </section>

        <p className="text-center text-sm text-gray-600">
          이미 계정이 있으신가요?{' '}
          <Link href={loginHref('/signup', returnTo)} className="font-semibold text-gray-900 underline">
            로그인
          </Link>
        </p>
      </main>

      <BottomBar>
        {error && (
          <p role="alert" className="mb-2 text-center text-sm text-red-600">
            {error}
          </p>
        )}
        <button
          type="button"
          onClick={submit}
          disabled={submitting}
          className={`flex w-full items-center justify-center gap-2 rounded-xl py-3.5 text-base font-semibold text-white ${canSubmit && !submitting ? 'bg-brand-600' : 'bg-gray-300'}`}
        >
          {submitting && <Loader2 className="size-5 animate-spin" aria-hidden />}
          가입하기
        </button>
      </BottomBar>
    </>
  )
}
