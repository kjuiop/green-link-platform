import Link from 'next/link'
import { BUSINESS } from '@/lib/legal'

/** 약관·처리방침 링크와 사업자 정보(전자상거래법 표시 사항). */
export function LegalFooter() {
  const contact = [BUSINESS.contactEmail, BUSINESS.contactPhone].filter(Boolean).join(' · ')
  return (
    <footer className="mx-auto max-w-3xl px-5 pb-8 pt-6 text-center text-xs leading-relaxed text-gray-400">
      <div className="flex justify-center gap-3 text-gray-500">
        <Link href="/terms" className="hover:underline">
          이용약관
        </Link>
        <Link href="/privacy" className="font-semibold text-gray-700 hover:underline">
          개인정보처리방침
        </Link>
      </div>
      {/* 항목 단위로만 줄바꿈: PC 는 · 로 이어 2줄, 모바일은 줄 앞에 · 가 오지 않게 간격만 */}
      <p className="mt-2 flex flex-wrap justify-center gap-x-3 lg:gap-x-2">
        {[
          BUSINESS.companyName,
          `대표 ${BUSINESS.ceoName}`,
          `사업자등록번호 ${BUSINESS.businessNumber}`,
          BUSINESS.mailOrderNumber && `통신판매업 신고 ${BUSINESS.mailOrderNumber}`,
        ]
          .filter(Boolean)
          .map((item, i) => (
            <span key={i} className="whitespace-nowrap">
              {i > 0 && <span className="mr-2 hidden text-gray-300 lg:inline">·</span>}
              {item}
            </span>
          ))}
      </p>
      <p className="flex flex-wrap justify-center gap-x-3 lg:gap-x-2">
        <span>{BUSINESS.address}</span>
        {contact && (
          <span className="whitespace-nowrap">
            <span className="mr-2 hidden text-gray-300 lg:inline">·</span>문의 {contact}
          </span>
        )}
      </p>
    </footer>
  )
}

/** 주문서·채팅 안의 링크. 입력 중인 주문과 대화가 사라지지 않게 새 탭으로 연다. */
export function PrivacyLink() {
  return (
    <Link href="/privacy" target="_blank" rel="noopener noreferrer" className="font-medium text-gray-600 underline">
      개인정보처리방침 보기
    </Link>
  )
}
