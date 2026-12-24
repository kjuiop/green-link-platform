'use client'

import Link from 'next/link'
import { useEffect, useState } from 'react'
import { day, signedWon, won } from '@/components/deposits/depositFormat'
import { fetchCustomerStatement } from '@/lib/api/depositApi'
import { DEPOSIT_METHOD_LABEL, type CustomerStatement as Statement, type DepositMethod } from '@/types/deposit'

const REASON_LABEL: Record<string, string> = {
  RECOGNIZED: '주문',
  CANCELLED: '취소',
  ADJUSTED: '수정',
}

/**
 * 고객 상세의 거래 장부(#1113) — 날짜순 매출(+)·입금(−)·환불(+, #1119)과 남은 잔액, 선수금(정상 입금 미배분 합).
 * AI flower(PG) 주문은 빠진다. 입금·미수 메뉴 권한이 없으면 아무것도 보이지 않는다.
 */
export function CustomerStatement({ brandId, customerId }: { brandId: number; customerId: number }) {
  const [state, setState] = useState<{ key: string; data: Statement | null } | null>(null)
  const key = `${brandId}-${customerId}`

  useEffect(() => {
    let cancelled = false
    fetchCustomerStatement(brandId, customerId)
      .then((d) => { if (!cancelled) setState({ key, data: d }) })
      .catch(() => { if (!cancelled) setState({ key, data: null }) })
    return () => { cancelled = true }
  }, [brandId, customerId, key])

  const s = state?.key === key ? state.data : null
  if (!s) return null

  return (
    <div>
      <div className="mb-2 flex flex-wrap items-baseline justify-between gap-2">
        <p className="flex items-center gap-2 text-sm font-medium">
          거래 장부
          <Link
            className="text-xs font-normal text-blue-600 underline"
            href={`/deposits/invoice?brandId=${brandId}&customerId=${customerId}`}
          >
            월말 청구서
          </Link>
        </p>
        <p className="text-xs text-gray-600">
          매출 {won(s.saleTotal)} · 입금 {won(s.depositTotal)}
          {s.refundTotal > 0 && <> · 환불 {won(s.refundTotal)}</>} ·{' '}
          {s.balance >= 0 ? (
            <>미수 <b className={s.balance > 0 ? 'text-red-600' : ''}>{won(s.balance)}</b></>
          ) : (
            <>받은 돈이 {won(-s.balance)} 많음</>
          )}
          {s.prepaidBalance > 0 && <> · 선수금 <b className="text-purple-700">{won(s.prepaidBalance)}</b></>}
        </p>
      </div>
      {s.lines.length === 0 ? (
        <p className="text-xs text-gray-500">거래 기록이 없어요.</p>
      ) : (
        <div className="max-h-64 overflow-y-auto rounded-md border border-gray-200">
          <table className="w-full text-xs">
            <thead className="sticky top-0 bg-gray-50 text-gray-500">
              <tr>
                <th className="px-2 py-1.5 text-left font-normal">날짜</th>
                <th className="px-2 py-1.5 text-left font-normal">내용</th>
                <th className="px-2 py-1.5 text-right font-normal">금액</th>
                <th className="px-2 py-1.5 text-right font-normal">잔액</th>
              </tr>
            </thead>
            <tbody className="divide-y">
              {s.lines.map((l, i) => (
                <tr key={`${l.type}-${l.refId}-${i}`}>
                  <td className="px-2 py-1.5 whitespace-nowrap">{day(l.at)}</td>
                  <td className="px-2 py-1.5">
                    {l.type === 'SALE'
                      ? `${l.label} ${REASON_LABEL[l.note ?? ''] ?? l.note ?? ''}`
                      : `${l.type === 'REFUND' ? '환불' : '입금'} · ${DEPOSIT_METHOD_LABEL[l.label as DepositMethod] ?? l.label}${l.note ? ` · ${l.note}` : ''}`}
                  </td>
                  <td className={`px-2 py-1.5 text-right whitespace-nowrap ${l.type === 'DEPOSIT' ? 'text-blue-600' : ''}`}>{signedWon(l.amount)}</td>
                  <td className="px-2 py-1.5 text-right whitespace-nowrap">{signedWon(l.balance)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  )
}
