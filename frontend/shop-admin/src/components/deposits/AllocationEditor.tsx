'use client'

import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/button'
import { fetchReceivables } from '@/lib/api/depositApi'
import type { AllocationInput, Receivable } from '@/types/deposit'
import { amountOf, day, errorMessage, won } from './depositFormat'

/** 배분 대상 주문 한 줄(미수 목록 또는 주문 상세에서 고정) */
export interface AllocationTarget {
  orderId: number
  orderNo: string
  createdAt: string | null
  ordererName: string
  outstanding: number
}

const toTarget = (r: Receivable): AllocationTarget => ({
  orderId: r.orderId,
  orderNo: r.orderNo,
  createdAt: r.createdAt,
  ordererName: r.ordererName,
  outstanding: r.outstanding,
})

/** 오래된 주문부터 미수금만큼 채운다(T-015) */
export function autoFill(targets: AllocationTarget[], budget: number): Record<number, string> {
  let left = budget
  const out: Record<number, string> = {}
  for (const t of targets) {
    const take = Math.max(0, Math.min(t.outstanding, left))
    out[t.orderId] = take > 0 ? String(take) : ''
    left -= take
  }
  return out
}

export function toInputs(values: Record<number, string>): AllocationInput[] {
  return Object.entries(values)
    .map(([orderId, v]) => ({ orderId: Number(orderId), amount: amountOf(v) }))
    .filter((a) => a.amount > 0)
}

interface Props {
  brandId: number
  /** 고객을 골랐으면 그 고객 미수만, 아니면 브랜드 전체 미수 */
  customerId: number | null
  /** 배분할 수 있는 돈(입금액 또는 미배분 잔액) */
  budget: number
  /** 주문 상세에서 열면 그 주문 하나로 고정 */
  fixed?: AllocationTarget
  values: Record<number, string>
  onChange: (values: Record<number, string>) => void
}

/**
 * 입금 배분 칸(#1113). 미수 주문이 오래된 순으로 나오고 [자동 채우기]로 오래된 것부터 채운다.
 * 칸은 직접 고칠 수 있고, 주문 미수보다 많거나 합계가 배분 가능액을 넘으면 빨갛게 보인다(서버도 다시 막는다).
 */
export function AllocationEditor({ brandId, customerId, budget, fixed, values, onChange }: Props) {
  const [loaded, setLoaded] = useState<{ key: string; targets: AllocationTarget[]; error: string } | null>(null)
  const key = `${brandId}-${customerId ?? 'all'}`

  useEffect(() => {
    if (fixed) return
    let cancelled = false
    fetchReceivables(brandId, customerId, 0, 100)
      .then((r) => { if (!cancelled) setLoaded({ key, targets: r.items.map(toTarget), error: '' }) })
      .catch((e) => { if (!cancelled) setLoaded({ key, targets: [], error: errorMessage(e, '미수 주문을 불러오지 못했습니다.') }) })
    return () => { cancelled = true }
  }, [brandId, customerId, key, fixed])

  const targets = fixed ? [fixed] : loaded?.key === key ? loaded.targets : null
  const error = !fixed && loaded?.key === key ? loaded.error : ''
  const total = Object.values(values).reduce((s, v) => s + amountOf(v), 0)
  const over = total > budget

  return (
    <div className="space-y-2">
      <div className="flex items-center justify-between">
        <span className="text-xs text-gray-500">
          배분 {won(total)} / 배분 가능 {won(budget)}
          {!over && budget - total > 0 && <> · 미배분 {won(budget - total)}</>}
        </span>
        <Button
          type="button"
          size="sm"
          variant="outline"
          disabled={!targets || targets.length === 0 || budget <= 0}
          onClick={() => targets && onChange(autoFill(targets, budget))}
        >
          자동 채우기
        </Button>
      </div>
      {over && <p className="text-xs text-red-600">배분 합계가 배분 가능 금액보다 많아요.</p>}
      {error && <p className="text-xs text-red-500">{error}</p>}
      {targets === null ? (
        <p className="py-3 text-center text-xs text-gray-400">미수 주문을 불러오는 중…</p>
      ) : targets.length === 0 ? (
        <p className="py-3 text-center text-xs text-gray-500">미수 주문이 없어요. 전액 미배분으로 등록돼요.</p>
      ) : (
        <ul className="max-h-60 divide-y overflow-y-auto rounded-md border border-gray-200">
          {targets.map((t) => {
            const v = values[t.orderId] ?? ''
            const tooMuch = amountOf(v) > t.outstanding
            return (
              <li key={t.orderId} className="flex items-center gap-2 px-3 py-2 text-sm">
                <div className="min-w-0 flex-1">
                  <p className="truncate font-medium">{t.orderNo}</p>
                  <p className="text-xs text-gray-500">
                    {t.createdAt ? `${day(t.createdAt)} · ` : ''}{t.ordererName} · 미수 {won(t.outstanding)}
                  </p>
                </div>
                <input
                  aria-label={`${t.orderNo} 배분 금액`}
                  inputMode="numeric"
                  className={`h-8 w-28 rounded-md border px-2 text-right text-sm ${tooMuch ? 'border-red-400 text-red-600' : 'border-gray-200'}`}
                  value={v}
                  placeholder="0"
                  onChange={(e) => onChange({ ...values, [t.orderId]: e.target.value.replace(/[^\d]/g, '') })}
                />
              </li>
            )
          })}
        </ul>
      )}
    </div>
  )
}
