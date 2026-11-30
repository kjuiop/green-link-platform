import Link from 'next/link'
import { ChevronLeft, Flower2 } from 'lucide-react'

export function HomeHeader() {
  return (
    <header className="flex items-center justify-between px-5 py-4 lg:hidden">
      <Link href="/" className="flex items-center gap-2 text-lg font-bold text-brand-700">
        <Flower2 className="size-6" aria-hidden />
        온우림 화환
      </Link>
      <Link href="/lookup" className="text-sm font-medium text-gray-600">
        주문 조회
      </Link>
    </header>
  )
}

const STEPS = ['행사 확인', '꽃집 선택', '주문서']

export function StepHeader({ title, backHref, step }: { title: string; backHref: string; step?: 1 | 2 | 3 }) {
  return (
    <header className="sticky top-0 z-10 border-b border-gray-100 bg-white/95 backdrop-blur">
      <div className="flex items-center gap-1 px-2 py-3">
        <Link href={backHref} aria-label="이전 화면" className="flex size-10 items-center justify-center text-gray-700">
          <ChevronLeft className="size-6" aria-hidden />
        </Link>
        <h1 className="text-base font-semibold lg:text-lg">{title}</h1>
      </div>
      {step && (
        <ol className="flex gap-1 px-5 pb-3" aria-label="진행 단계">
          {STEPS.map((label, index) => (
            <li key={label} className="flex-1">
              <div className={`h-1 rounded-full ${index < step ? 'bg-brand-500' : 'bg-gray-200'}`} />
              <span className={`mt-1 block text-xs ${index + 1 === step ? 'font-semibold text-brand-700' : 'text-gray-400'}`}>
                {label}
              </span>
            </li>
          ))}
        </ol>
      )}
    </header>
  )
}
