'use client'

import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Skeleton } from '@/components/ui/skeleton'
import { adjustCustomerPoints, fetchCustomerPoints } from '@/lib/api/customerApi'
import { POINT_REASON_MAX, POINT_TYPE_LABEL, type AdminPointSummary } from '@/types/customer'

function dateTime(value: string): string {
  return value.replace('T', ' ').slice(0, 16)
}

function points(n: number): string {
  return `${n.toLocaleString('ko-KR')}P`
}

function errorMessage(e: unknown, fallback: string): string {
  return e instanceof Error ? e.message : fallback
}

type Direction = 'GIVE' | 'TAKE'

/**
 * 고객 상세 안의 포인트 — 잔액·누적 합계·내역, 회원이면 지급·차감(사유 필수).
 * 직원 접수 주문은 고객·상품 적립률로 전액 입금 때 적립(#1207), AI flower 주문은 배송 완료 때 5%.
 */
export function CustomerPoints({ brandId, customerId, member }: { brandId: number; customerId: number; member: boolean }) {
  const [data, setData] = useState<AdminPointSummary | null>(null)
  const [loadError, setLoadError] = useState('')
  const [direction, setDirection] = useState<Direction>('GIVE')
  const [amount, setAmount] = useState('')
  const [reason, setReason] = useState('')
  const [saving, setSaving] = useState(false)
  const [formError, setFormError] = useState('')

  useEffect(() => {
    let cancelled = false
    fetchCustomerPoints(brandId, customerId)
      .then((d) => !cancelled && setData(d))
      .catch((e) => !cancelled && setLoadError(errorMessage(e, '포인트를 불러오지 못했습니다.')))
    return () => {
      cancelled = true
    }
  }, [brandId, customerId])

  const value = Number(amount)
  const validAmount = Number.isInteger(value) && value > 0 && value <= 10_000_000
  const trimmedReason = reason.trim()
  const canSubmit = validAmount && trimmedReason.length > 0 && trimmedReason.length <= POINT_REASON_MAX && !saving

  async function submit() {
    if (!canSubmit) return
    const delta = direction === 'GIVE' ? value : -value
    const label = direction === 'GIVE' ? '지급' : '차감'
    if (!window.confirm(`${points(value)}를 ${label}할까요?\n사유: ${trimmedReason}`)) return
    setSaving(true)
    setFormError('')
    try {
      setData(await adjustCustomerPoints(brandId, customerId, delta, trimmedReason))
      setAmount('')
      setReason('')
    } catch (e) {
      setFormError(errorMessage(e, `포인트를 ${label}하지 못했습니다.`))
    } finally {
      setSaving(false)
    }
  }

  return (
    <section className="space-y-3">
      <p className="text-sm font-medium">포인트</p>
      {loadError ? (
        <p className="text-sm text-red-600">{loadError}</p>
      ) : !data ? (
        <Skeleton className="h-16 w-full" />
      ) : (
        <>
          <div className="flex items-baseline justify-between rounded-md bg-gray-50 px-3 py-2">
            <span className="text-lg font-semibold">{points(data.balance)}</span>
            {data.pending > 0 && <span className="text-xs text-gray-500">적립 예정 {points(data.pending)} (배송 완료 시)</span>}
          </div>

          {data.totals && (
            <dl className="grid grid-cols-4 gap-2 text-center text-xs">
              {[
                ['누적 적립', data.totals.earned],
                ['사용', data.totals.used],
                ['취소·환수', data.totals.cancelled],
                ['관리자 조정', data.totals.adjusted],
              ].map(([label, n]) => (
                <div key={label} className="rounded-md border border-gray-100 px-1 py-1.5">
                  <dt className="text-gray-500">{label}</dt>
                  <dd className="font-medium">{points(n as number)}</dd>
                </div>
              ))}
            </dl>
          )}

          {member ? (
            <div className="space-y-2 rounded-md border border-gray-100 p-3">
              <div className="flex gap-2">
                <select
                  aria-label="지급·차감"
                  value={direction}
                  onChange={(e) => setDirection(e.target.value as Direction)}
                  className="h-9 rounded-md border border-gray-200 px-2 text-sm"
                >
                  <option value="GIVE">지급</option>
                  <option value="TAKE">차감</option>
                </select>
                <Input
                  inputMode="numeric"
                  placeholder="포인트"
                  value={amount}
                  onChange={(e) => setAmount(e.target.value.replace(/\D/g, ''))}
                  className="w-32"
                />
              </div>
              <Input
                placeholder="사유 (필수, 고객 화면에도 보여요) 예) 배송 지연 보상"
                value={reason}
                maxLength={POINT_REASON_MAX}
                onChange={(e) => setReason(e.target.value)}
              />
              {formError && <p className="text-sm text-red-600">{formError}</p>}
              <Button size="sm" disabled={!canSubmit} onClick={submit}>
                {saving ? '처리 중…' : direction === 'GIVE' ? '지급하기' : '차감하기'}
              </Button>
            </div>
          ) : (
            <p className="text-xs text-gray-400">
              직원 접수 주문은 기본 적립률로 적립돼요. 관리자 지급·차감은 회원만 할 수 있어요.
            </p>
          )}

          {data.items.length === 0 ? (
            <p className="text-sm text-gray-400">포인트 내역이 없습니다.</p>
          ) : (
            <ul className="divide-y divide-gray-100 rounded-md border border-gray-100">
              {data.items.map((t) => (
                <li key={t.id} className="flex items-start justify-between gap-2 px-3 py-2 text-sm">
                  <div className="min-w-0">
                    <p className="font-medium">{POINT_TYPE_LABEL[t.type]}</p>
                    <p className="truncate text-xs text-gray-500">
                      {dateTime(t.createdAt)}
                      {t.orderNo && ` · ${t.orderNo}`}
                      {t.reason && ` · ${t.reason}`}
                      {t.adminName && ` · ${t.adminName}`}
                    </p>
                  </div>
                  <div className="shrink-0 text-right">
                    <p className={t.amount > 0 ? 'font-semibold text-green-700' : 'font-semibold text-gray-700'}>
                      {t.amount > 0 ? '+' : ''}
                      {points(t.amount)}
                    </p>
                    <p className="text-xs text-gray-400">잔액 {points(t.balanceAfter)}</p>
                  </div>
                </li>
              ))}
            </ul>
          )}
        </>
      )}
    </section>
  )
}
