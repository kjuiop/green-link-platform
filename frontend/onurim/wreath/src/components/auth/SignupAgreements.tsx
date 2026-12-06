'use client'

import Link from 'next/link'
import { Check } from 'lucide-react'
import { MARKETING_CHANNELS, SIGNUP_OPTIONAL_ITEMS, SIGNUP_OPTIONAL_PURPOSE } from '@/lib/legal'

export type Agreements = { age14: boolean; terms: boolean; privacy: boolean; optional: boolean; marketing: boolean }

export const NO_AGREEMENTS: Agreements = { age14: false, terms: false, privacy: false, optional: false, marketing: false }

export function hasRequiredAgreements(agreements: Agreements): boolean {
  return agreements.age14 && agreements.terms && agreements.privacy
}

const ITEMS: { key: keyof Agreements; required: boolean; label: string; detail?: string; href?: string }[] = [
  // 법정대리인 동의 절차가 없어 만 14세 미만은 가입할 수 없다(개인정보 보호법 제22조의2)
  { key: 'age14', required: true, label: '만 14세 이상입니다' },
  { key: 'terms', required: true, label: '이용약관 동의', href: '/terms' },
  {
    key: 'privacy',
    required: true,
    label: '개인정보 수집·이용 동의',
    detail: '이름, 휴대폰 번호 · 주문·배송, 배송 완료 사진 문자, 주문 연락',
    href: '/privacy#items',
  },
  {
    key: 'optional',
    required: false,
    label: '선택 정보 수집·이용 동의',
    detail: `${SIGNUP_OPTIONAL_ITEMS} · ${SIGNUP_OPTIONAL_PURPOSE}`,
    href: '/privacy#items',
  },
  {
    key: 'marketing',
    required: false,
    label: '광고성 정보 수신 동의',
    detail: `${MARKETING_CHANNELS}로 생일 혜택·이벤트 안내`,
    href: '/privacy#marketing',
  },
]

function Checkbox({ checked }: { checked: boolean }) {
  return (
    <span
      aria-hidden
      className={`flex size-5 shrink-0 items-center justify-center rounded-full border ${
        checked ? 'border-brand-600 bg-brand-600 text-white' : 'border-gray-300 bg-white text-transparent'
      }`}
    >
      <Check className="size-3.5" strokeWidth={3} />
    </span>
  )
}

/** 회원가입 동의: 전체 동의 + 필수 3개(만 14세 이상 포함) + 선택 2개. [보기]는 입력값이 사라지지 않게 새 탭으로 연다. */
export function SignupAgreements({ value, onChange }: { value: Agreements; onChange: (next: Agreements) => void }) {
  const all = ITEMS.every((item) => value[item.key])

  return (
    <div className="rounded-2xl border border-gray-200">
      <label className="flex cursor-pointer items-center gap-3 border-b border-gray-100 px-4 py-3.5">
        <input
          type="checkbox"
          className="sr-only"
          checked={all}
          onChange={() => onChange({ age14: !all, terms: !all, privacy: !all, optional: !all, marketing: !all })}
        />
        <Checkbox checked={all} />
        <span className="text-base font-semibold text-gray-900">전체 동의</span>
      </label>
      <ul className="space-y-1 px-4 py-3">
        {ITEMS.map((item) => (
          <li key={item.key} className="flex items-start gap-3 py-1.5">
            <label className="flex flex-1 cursor-pointer items-start gap-3">
              <input
                type="checkbox"
                className="sr-only"
                checked={value[item.key]}
                onChange={() => onChange({ ...value, [item.key]: !value[item.key] })}
              />
              <Checkbox checked={value[item.key]} />
              <span className="text-sm">
                <span className={item.required ? 'font-medium text-brand-700' : 'text-gray-500'}>
                  ({item.required ? '필수' : '선택'})
                </span>{' '}
                <span className="text-gray-800">{item.label}</span>
                {item.detail && <span className="mt-0.5 block text-xs text-gray-500">{item.detail}</span>}
              </span>
            </label>
            {item.href && (
              <Link
                href={item.href}
                target="_blank"
                rel="noopener noreferrer"
                className="shrink-0 pt-0.5 text-xs text-gray-500 underline"
              >
                보기
              </Link>
            )}
          </li>
        ))}
      </ul>
    </div>
  )
}
