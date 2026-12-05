'use client'

import { Suspense, useEffect, useState } from 'react'
import Link from 'next/link'
import { useRouter, useSearchParams } from 'next/navigation'
import { Loader2 } from 'lucide-react'
import { StepHeader } from '@/components/Header'
import { Field, inputClass } from '@/components/Field'
import { KakaoLoginButton } from '@/components/auth/KakaoLoginButton'
import { ApiError, loginWithPassword } from '@/lib/api/wreathApi'
import { authStore } from '@/lib/auth/authStore'
import { safeReturnTo, signupHref } from '@/lib/auth/returnTo'

// 카카오 로그인 콜백이 실패하면 /login?error=... 로 돌아온다
const KAKAO_ERRORS: Record<string, string> = {
  kakao: '카카오 로그인에 실패했어요. 다시 시도해 주세요.',
  kakao_phone: '카카오 계정에 휴대폰 번호가 없어요. 일반 회원가입을 이용해 주세요.',
  kakao_linked: '이 휴대폰 번호는 다른 카카오 계정과 연결되어 있어요. 아이디로 로그인해 주세요.',
}

export default function LoginPage() {
  return (
    <Suspense>
      <LoginForm />
    </Suspense>
  )
}

/**
 * 일반 로그인(아이디·비밀번호) + 카카오 간편로그인. 카카오는 우리 가입 화면 없이 카카오 동의만으로 가입된다.
 * 아이디 로그인은 shop-api(회원 토큰은 httpOnly 쿠키), 카카오는 연동 전이라 아직 Mock 이다.
 */
function LoginForm() {
  const router = useRouter()
  const searchParams = useSearchParams()
  const returnTo = safeReturnTo(searchParams.get('returnTo'))
  const kakaoError = KAKAO_ERRORS[searchParams.get('error') ?? ''] ?? null
  const [loginId, setLoginId] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  // 이미 로그인했으면 돌아갈 화면으로
  useEffect(() => {
    if (authStore.getSnapshot()) router.replace(returnTo)
  }, [router, returnTo])

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    if (submitting) return
    if (!loginId.trim() || !password) {
      setError('아이디와 비밀번호를 입력해 주세요.')
      return
    }
    setSubmitting(true)
    setError(null)
    try {
      await loginWithPassword(loginId, password)
      router.replace(returnTo)
    } catch (err) {
      setError(err instanceof ApiError ? err.message : '로그인하지 못했어요. 잠시 후 다시 시도해 주세요.')
      setSubmitting(false)
    }
  }

  return (
    <>
      <StepHeader title="로그인" backHref={returnTo} />
      <main className="flex-1 px-5 pb-10 pt-6 lg:mx-auto lg:w-full lg:max-w-sm lg:pt-16">
        <form onSubmit={submit} className="space-y-4" noValidate>
          <Field label="아이디">
            <input
              value={loginId}
              onChange={(e) => setLoginId(e.target.value)}
              autoComplete="username"
              autoCapitalize="none"
              placeholder="아이디"
              className={inputClass}
            />
          </Field>
          <Field label="비밀번호">
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete="current-password"
              placeholder="비밀번호"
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
            로그인
          </button>
        </form>

        <div className="mt-4 flex items-center justify-center gap-3 text-sm text-gray-600">
          <button type="button" onClick={() => setNotice('비밀번호 찾기는 준비 중이에요. 고객센터로 문의해 주세요.')}>
            비밀번호 찾기
          </button>
          <span aria-hidden className="text-gray-300">
            |
          </span>
          <Link href={signupHref(returnTo)} className="font-semibold text-gray-900">
            회원가입
          </Link>
        </div>
        {notice && (
          <p role="status" className="mt-2 text-center text-xs text-gray-500">
            {notice}
          </p>
        )}

        <div className="my-8 flex items-center gap-3 text-xs text-gray-400">
          <span className="h-px flex-1 bg-gray-200" />
          또는
          <span className="h-px flex-1 bg-gray-200" />
        </div>

        <KakaoLoginButton label="카카오로 시작하기" className="w-full" returnTo={returnTo} />
        {kakaoError && (
          <p role="alert" className="mt-2 text-center text-sm text-red-600">
            {kakaoError}
          </p>
        )}
        <p className="mt-3 text-center text-xs leading-relaxed text-gray-500">
          카카오로 시작하면{' '}
          <Link href="/terms" target="_blank" rel="noopener noreferrer" className="underline">
            이용약관
          </Link>
          과{' '}
          <Link href="/privacy" target="_blank" rel="noopener noreferrer" className="underline">
            개인정보처리방침
          </Link>
          에 동의하는 것으로 봅니다.
        </p>
      </main>
    </>
  )
}
