'use client'

import { useEffect, useState } from 'react'
import { DepositDialog } from '@/components/deposits/DepositDialog'
import { Button } from '@/components/ui/button'
import { day, won } from '@/components/deposits/depositFormat'
import { applyPrepaidToOrder, fetchOrderDeposit } from '@/lib/api/depositApi'
import { DEPOSIT_METHOD_LABEL, RECEIVABLE_STATUS_LABEL, type OrderDeposit } from '@/types/deposit'

interface Props {
  brandId: number
  orderId: number
  orderNo: string
  createdAt: string
  ordererName: string
  customer: { id: number; name: string } | null
  /** 주문이 바뀌면(수정·취소) 다시 읽는다 */
  version: number
}

/**
 * 주문 상세의 입금 상태(#1113) — 미입금/부분 입금/입금 완료/과입금, 배분된 입금, [입금 등록].
 * 고객 선수금이 있으면 [선수금으로 결제](#1119, 누를 때만 — 자동 차감 없음).
 * 입금·미수 메뉴 권한이 없으면(403) 아무것도 보이지 않는다.
 */
export function OrderDepositSection({ brandId, orderId, orderNo, createdAt, ordererName, customer, version }: Props) {
  const [state, setState] = useState<{ key: string; data: OrderDeposit | null } | null>(null)
  const [reload, setReload] = useState(0)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const key = `${brandId}-${orderId}-${version}-${reload}`

  useEffect(() => {
    let cancelled = false
    fetchOrderDeposit(brandId, orderId)
      .then((d) => { if (!cancelled) setState({ key, data: d }) })
      .catch(() => { if (!cancelled) setState({ key, data: null }) })
    return () => { cancelled = true }
  }, [brandId, orderId, key])

  const d = state?.key === key ? state.data : null
  // 결제 전·취소돼 매출도 배분도 없는 주문은 보여 줄 것이 없다
  if (!d || (d.status === 'NONE' && d.allocations.length === 0)) return null
  const badge = RECEIVABLE_STATUS_LABEL[d.status]
  const canUsePrepaid = (d.status === 'UNPAID' || d.status === 'PARTIAL') && d.prepaidBalance > 0
  const willUse = Math.min(d.outstanding, d.prepaidBalance)

  async function payWithPrepaid() {
    if (!window.confirm(`선수금 ${won(d!.prepaidBalance)} 중 ${won(willUse)}을 이 주문 미수 ${won(d!.outstanding)}에 쓸까요?`)) return
    setBusy(true)
    setError('')
    try {
      await applyPrepaidToOrder(brandId, orderId)
      setReload((n) => n + 1)
    } catch (e) {
      setError(e instanceof Error ? e.message : '선수금을 쓰지 못했습니다.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="mt-2 space-y-1.5 rounded-md border border-gray-200 px-3 py-2">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-sm">
          <span className={`rounded px-1.5 py-0.5 text-xs font-medium ${badge.className}`}>{badge.label}</span>
          {d.status !== 'PG' && d.status !== 'NONE' && (
            <span className="text-xs text-gray-600">
              입금 {won(d.allocated)} · 미수 <b className={d.outstanding > 0 ? 'text-red-600' : ''}>{won(Math.max(d.outstanding, 0))}</b>
            </span>
          )}
        </div>
        {(d.status === 'UNPAID' || d.status === 'PARTIAL') && (
          <div className="flex items-center gap-2">
          {canUsePrepaid && (
            <Button size="sm" variant="outline" disabled={busy} onClick={() => void payWithPrepaid()}>
              선수금으로 결제({won(willUse)})
            </Button>
          )}
          <DepositDialog
            brandId={brandId}
            initialCustomer={customer}
            fixedOrder={{ orderId, orderNo, createdAt, ordererName, outstanding: d.outstanding }}
            onSaved={() => setReload((n) => n + 1)}
          />
          </div>
        )}
      </div>
      {canUsePrepaid && <p className="text-xs text-purple-700">이 고객 선수금 {won(d.prepaidBalance)}</p>}
      {error && <p className="text-xs text-red-600">{error}</p>}
      {d.status === 'OVERPAID' && (
        <p className="text-xs text-purple-700">
          받은 돈이 {won(-d.outstanding)} 더 많아요 — 환불하거나 입금·미수 화면에서 배분을 해제해 다른 주문에 배분해 주세요.
        </p>
      )}
      {d.allocations.length > 0 && (
        <ul className="space-y-0.5 text-xs text-gray-600">
          {d.allocations.map((a) => (
            <li key={a.allocationId} className={a.active ? '' : 'text-gray-400 line-through'}>
              {day(a.receivedOn)} · {DEPOSIT_METHOD_LABEL[a.method]}
              {a.depositorName ? ` · ${a.depositorName}` : ''} · {won(a.amount)}
              {!a.active && ' (해제·취소)'}
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
