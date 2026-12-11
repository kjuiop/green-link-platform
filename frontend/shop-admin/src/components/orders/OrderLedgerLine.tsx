'use client'

import { useEffect, useState } from 'react'
import { fetchOrderLedger } from '@/lib/api/ledgerApi'
import type { LedgerTotals } from '@/types/ledger'

const won = (n: number) => `${n.toLocaleString('ko-KR')}원`

/**
 * 주문 상세의 장부 한 줄(#1111) — 누적 매출·원가·이익. 장부 메뉴 권한이 없으면(403) 아무것도 보이지 않는다.
 * version 이 바뀌면(수정·발주·취소) 다시 읽는다.
 */
export function OrderLedgerLine({ brandId, orderId, version }: { brandId: number; orderId: number; version: number }) {
  const [state, setState] = useState<{ key: string; totals: LedgerTotals | null } | null>(null)
  const key = `${brandId}-${orderId}-${version}`

  useEffect(() => {
    let cancelled = false
    fetchOrderLedger(brandId, orderId)
      .then((t) => { if (!cancelled) setState({ key, totals: t }) })
      .catch(() => { if (!cancelled) setState({ key, totals: null }) })
    return () => { cancelled = true }
  }, [brandId, orderId, key])

  const t = state?.key === key ? state.totals : null
  if (!t) return null
  return (
    <p className="mt-1 text-right text-xs text-gray-500">
      장부 매출 {won(t.sale)} · 원가 {t.costMissing ? <span className="text-red-600">미등록</span> : won(t.cost)} · 이익{' '}
      {t.costMissing ? <span className="text-red-600">확정 아님</span> : <b className="text-gray-700">{won(t.profit)}</b>}
    </p>
  )
}
