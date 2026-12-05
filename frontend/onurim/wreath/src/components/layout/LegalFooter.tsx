import Link from 'next/link'
import { BUSINESS } from '@/lib/legal'

/** 약관·처리방침 링크와 사업자 정보(전자상거래법 표시 사항). */
export function LegalFooter({ compact = false }: { compact?: boolean }) {
  const contact = [BUSINESS.contactEmail, BUSINESS.contactPhone].filter(Boolean).join(' · ')
  return (
    <footer className={`text-xs leading-relaxed text-gray-400 ${compact ? 'px-3 pt-3' : 'px-5 pb-8 pt-6'}`}>
      <div className="flex gap-3 text-gray-500">
        <Link href="/terms" className="hover:underline">
          이용약관
        </Link>
        <Link href="/privacy" className="font-semibold text-gray-700 hover:underline">
          개인정보처리방침
        </Link>
      </div>
      <p className="mt-2">
        {BUSINESS.companyName} · 대표 {BUSINESS.ceoName} · 사업자등록번호 {BUSINESS.businessNumber}
      </p>
      {!compact && (
        <>
          {BUSINESS.mailOrderNumber && <p>통신판매업 신고 {BUSINESS.mailOrderNumber}</p>}
          <p>{BUSINESS.address}</p>
          {contact && <p>문의 {contact}</p>}
        </>
      )}
    </footer>
  )
}

export function PrivacyLink() {
  return (
    <Link href="/privacy" className="font-medium text-gray-600 underline">
      개인정보처리방침 보기
    </Link>
  )
}
