'use client'

import { useState } from 'react'
import { Dialog } from '@base-ui/react/dialog'
import { Button } from '@/components/ui/button'
import { CustomerPicker } from '@/components/customers/CustomerPicker'
import {
  allocateDeposit,
  assignDepositCustomer,
  cancelDeposit,
  cancelRefund,
  refundDeposit,
  releaseAllocation,
} from '@/lib/api/depositApi'
import { DEPOSIT_CANCEL_REASON_MAX, DEPOSIT_METHOD_LABEL, type Deposit, type DepositMethod } from '@/types/deposit'
import { AllocationEditor, toInputs } from './AllocationEditor'
import { amountOf, day, errorMessage, today, won } from './depositFormat'

const FIELD = 'h-9 w-full rounded-md border border-gray-200 bg-white px-2 text-sm'

interface Props {
  brandId: number
  deposit: Deposit | null
  onClose: () => void
  onChanged: (deposit: Deposit) => void
}

/**
 * 입금 상세(#1113) — 배분 내역, 배분 해제, 미배분 잔액 추가 배분, 입금 취소(사유 필수).
 * #1119: 환불 기록·취소(미배분 안에서), 고객 미지정 입금에 고객 지정. 해제·취소는 지우지 않고 기록으로 남는다.
 */
export function DepositDetailDialog({ brandId, deposit, onClose, onChanged }: Props) {
  const [values, setValues] = useState<Record<number, string>>({})
  const [adding, setAdding] = useState(false)
  const [cancelling, setCancelling] = useState(false)
  const [reason, setReason] = useState('')
  const [refunding, setRefunding] = useState(false)
  const [refund, setRefund] = useState({ refundedOn: '', method: 'TRANSFER' as DepositMethod, amount: '', reason: '' })
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  function reset() {
    setValues({})
    setAdding(false)
    setCancelling(false)
    setReason('')
    setRefunding(false)
    setError('')
  }

  function startRefund(d: Deposit) {
    setRefund({ refundedOn: today(), method: d.method, amount: String(d.unallocatedAmount), reason: '' })
    setRefunding(true)
    setAdding(false)
    setCancelling(false)
  }

  async function run(action: () => Promise<Deposit>, fallback: string) {
    setBusy(true)
    setError('')
    try {
      const next = await action()
      reset()
      onChanged(next)
    } catch (e) {
      setError(errorMessage(e, fallback))
    } finally {
      setBusy(false)
    }
  }

  if (!deposit) return null
  const active = deposit.status === 'ACTIVE'
  const allocating = Object.values(values).reduce((s, v) => s + amountOf(v), 0)
  const trimmed = reason.trim()
  const refundAmount = amountOf(refund.amount)
  const canRefund = !busy && refundAmount > 0 && refundAmount <= deposit.unallocatedAmount && refund.reason.trim().length > 0
    && refund.reason.trim().length <= DEPOSIT_CANCEL_REASON_MAX && refund.refundedOn >= deposit.receivedOn && refund.refundedOn <= today()
  const activeRefunds = deposit.refunds.filter((r) => r.active)

  return (
    <Dialog.Root open onOpenChange={(next) => { if (!next && !busy) { reset(); onClose() } }}>
      <Dialog.Portal>
        <Dialog.Backdrop className="fixed inset-0 z-[60] bg-black/30" />
        <Dialog.Popup className="fixed top-1/2 left-1/2 z-[60] flex max-h-[90vh] w-[calc(100%-2rem)] max-w-lg -translate-x-1/2 -translate-y-1/2 flex-col rounded-lg bg-white p-4 shadow-xl">
          <Dialog.Title className="text-base font-semibold">
            입금 {won(deposit.amount)}
            {!active && <span className="ml-2 rounded bg-gray-100 px-1.5 py-0.5 text-xs text-gray-600">취소됨</span>}
          </Dialog.Title>
          <Dialog.Description className="mt-1 text-xs text-gray-500">
            {day(deposit.receivedOn)} · {DEPOSIT_METHOD_LABEL[deposit.method]} · {deposit.customerName ?? '고객 미지정'}
            {deposit.depositorName ? ` · 입금자 ${deposit.depositorName}` : ''}
            {deposit.createdByName ? ` · 등록 ${deposit.createdByName}` : ''}
          </Dialog.Description>
          <div className="mt-3 min-h-0 flex-1 space-y-3 overflow-y-auto pr-1">
            {deposit.memo && <p className="rounded-md bg-gray-50 px-3 py-2 text-sm whitespace-pre-wrap">{deposit.memo}</p>}
            {!active && (
              <p className="rounded-md bg-gray-50 px-3 py-2 text-sm text-gray-600">
                취소 사유: {deposit.cancelReason} · 배분은 모두 무효예요.
              </p>
            )}
            {active && deposit.customerId === null && (
              <div className="space-y-1 rounded-md border border-amber-200 bg-amber-50 p-3">
                <p className="text-xs text-amber-800">고객 미지정 입금이에요. 고객을 정하면 미배분이 그 고객의 선수금이 돼요.</p>
                <CustomerPicker
                  brandId={brandId}
                  label="입금 고객 지정"
                  placeholder="고객 지정(이름·휴대폰·상호)"
                  onPick={(c) => {
                    if (!window.confirm(`이 입금의 고객을 ${c.name}(으)로 정할까요?\n정한 뒤에는 바꿀 수 없어요.`)) return
                    void run(() => assignDepositCustomer(brandId, deposit.id, c.id), '고객을 지정하지 못했습니다.')
                  }}
                />
              </div>
            )}
            <div className="grid grid-cols-4 gap-2 text-center text-sm">
              <div className="rounded-md bg-gray-50 py-2"><p className="text-xs text-gray-500">입금</p>{won(deposit.amount)}</div>
              <div className="rounded-md bg-gray-50 py-2"><p className="text-xs text-gray-500">배분</p>{won(deposit.allocatedAmount)}</div>
              <div className="rounded-md bg-gray-50 py-2"><p className="text-xs text-gray-500">환불</p>{won(deposit.refundedAmount)}</div>
              <div className="rounded-md bg-gray-50 py-2">
                <p className="text-xs text-gray-500">미배분</p>
                <span className={deposit.unallocatedAmount > 0 ? 'font-semibold text-amber-700' : ''}>{won(deposit.unallocatedAmount)}</span>
              </div>
            </div>

            <div>
              <p className="mb-1 text-sm font-medium">배분 내역</p>
              {deposit.allocations.length === 0 ? (
                <p className="text-xs text-gray-500">아직 배분하지 않았어요.</p>
              ) : (
                <ul className="divide-y rounded-md border border-gray-200">
                  {deposit.allocations.map((a) => (
                    <li key={a.id} className="flex items-center gap-2 px-3 py-2 text-sm">
                      <span className={`flex-1 ${a.active ? '' : 'text-gray-400 line-through'}`}>
                        {a.orderNo ?? `#${a.orderId}`} · {won(a.amount)}
                      </span>
                      {a.releasedAt && <span className="text-xs text-gray-400">해제 {day(a.releasedAt)}</span>}
                      {a.active && active && (
                        <Button
                          size="sm"
                          variant="outline"
                          disabled={busy}
                          onClick={() => {
                            if (!window.confirm(`${a.orderNo ?? a.orderId} 배분 ${won(a.amount)}을 해제할까요?\n그 금액은 다시 미배분이 돼요.`)) return
                            void run(() => releaseAllocation(brandId, deposit.id, a.id), '배분을 해제하지 못했습니다.')
                          }}
                        >
                          해제
                        </Button>
                      )}
                    </li>
                  ))}
                </ul>
              )}
            </div>

            {deposit.refunds.length > 0 && (
              <div>
                <p className="mb-1 text-sm font-medium">환불 내역</p>
                <ul className="divide-y rounded-md border border-gray-200">
                  {deposit.refunds.map((r) => (
                    <li key={r.id} className="flex items-center gap-2 px-3 py-2 text-sm">
                      <span className={`flex-1 ${r.active ? '' : 'text-gray-400 line-through'}`}>
                        {day(r.refundedOn)} · {DEPOSIT_METHOD_LABEL[r.method]} · {won(r.amount)} · {r.reason}
                      </span>
                      {r.cancelledAt && <span className="text-xs text-gray-400">취소: {r.cancelReason}</span>}
                      {r.active && active && (
                        <Button
                          size="sm"
                          variant="outline"
                          disabled={busy}
                          onClick={() => {
                            const why = window.prompt(`환불 ${won(r.amount)} 기록을 취소할까요? 취소 사유를 적어 주세요.\n그 금액은 다시 미배분이 돼요.`)
                            if (!why || !why.trim()) return
                            void run(() => cancelRefund(brandId, deposit.id, r.id, why.trim()), '환불을 취소하지 못했습니다.')
                          }}
                        >
                          환불 취소
                        </Button>
                      )}
                    </li>
                  ))}
                </ul>
              </div>
            )}

            {active && deposit.unallocatedAmount > 0 && refunding && (
              <div className="space-y-2 rounded-md border border-gray-200 p-3">
                <p className="text-sm font-medium">환불 기록 <span className="text-xs font-normal text-gray-500">(실제 송금은 따로 해 주세요)</span></p>
                <div className="grid grid-cols-2 gap-2">
                  <input type="date" aria-label="환불일" className={FIELD} min={deposit.receivedOn} max={today()} value={refund.refundedOn}
                    onChange={(e) => setRefund({ ...refund, refundedOn: e.target.value })} />
                  <select aria-label="환불 수단" className={FIELD} value={refund.method}
                    onChange={(e) => setRefund({ ...refund, method: e.target.value as DepositMethod })}>
                    {(Object.keys(DEPOSIT_METHOD_LABEL) as DepositMethod[]).map((m) => <option key={m} value={m}>{DEPOSIT_METHOD_LABEL[m]}</option>)}
                  </select>
                  <input aria-label="환불 금액" inputMode="numeric" className={`${FIELD} text-right`} value={refund.amount}
                    onChange={(e) => setRefund({ ...refund, amount: e.target.value.replace(/[^\d]/g, '') })} />
                  <input aria-label="환불 사유" maxLength={DEPOSIT_CANCEL_REASON_MAX} placeholder="사유(필수)" className={FIELD} value={refund.reason}
                    onChange={(e) => setRefund({ ...refund, reason: e.target.value })} />
                </div>
                {refundAmount > deposit.unallocatedAmount && <p className="text-xs text-red-600">미배분 {won(deposit.unallocatedAmount)}까지 환불할 수 있어요.</p>}
                <div className="flex justify-end gap-2">
                  <Button size="sm" variant="outline" disabled={busy} onClick={() => setRefunding(false)}>그만두기</Button>
                  <Button
                    size="sm"
                    disabled={!canRefund}
                    onClick={() => void run(() => refundDeposit(brandId, deposit.id, {
                      refundedOn: refund.refundedOn, method: refund.method, amount: refundAmount, reason: refund.reason.trim(),
                    }), '환불을 기록하지 못했습니다.')}
                  >
                    환불 기록
                  </Button>
                </div>
              </div>
            )}

            {active && deposit.unallocatedAmount > 0 && !refunding && (
              adding ? (
                <div className="space-y-2 rounded-md border border-gray-200 p-3">
                  <p className="text-sm font-medium">미배분 {won(deposit.unallocatedAmount)} 배분</p>
                  <AllocationEditor
                    brandId={brandId}
                    customerId={deposit.customerId}
                    budget={deposit.unallocatedAmount}
                    values={values}
                    onChange={setValues}
                  />
                  <div className="flex justify-end gap-2">
                    <Button size="sm" variant="outline" disabled={busy} onClick={() => { setAdding(false); setValues({}) }}>그만두기</Button>
                    <Button
                      size="sm"
                      disabled={busy || allocating <= 0 || allocating > deposit.unallocatedAmount}
                      onClick={() => void run(() => allocateDeposit(brandId, deposit.id, toInputs(values)), '배분하지 못했습니다.')}
                    >
                      배분
                    </Button>
                  </div>
                </div>
              ) : (
                <div className="flex gap-2">
                  <Button size="sm" variant="outline" onClick={() => { setAdding(true); setCancelling(false) }}>미배분 배분하기</Button>
                  <Button size="sm" variant="outline" onClick={() => startRefund(deposit)}>환불 기록</Button>
                </div>
              )
            )}

            {active && activeRefunds.length > 0 && (
              <p className="text-xs text-gray-500">환불 기록이 있어 입금을 취소할 수 없어요. 환불을 먼저 취소해 주세요.</p>
            )}
            {active && activeRefunds.length === 0 && (
              cancelling ? (
                <div className="space-y-2 rounded-md border border-red-200 bg-red-50 p-3">
                  <p className="text-sm font-medium text-red-800">입금 취소 — 배분이 모두 무효가 되고 미수가 다시 생겨요.</p>
                  <input
                    aria-label="취소 사유"
                    maxLength={DEPOSIT_CANCEL_REASON_MAX}
                    placeholder="취소 사유(필수)"
                    className="h-9 w-full rounded-md border border-red-200 bg-white px-2 text-sm"
                    value={reason}
                    onChange={(e) => setReason(e.target.value)}
                  />
                  <div className="flex justify-end gap-2">
                    <Button size="sm" variant="outline" disabled={busy} onClick={() => { setCancelling(false); setReason('') }}>그만두기</Button>
                    <Button
                      size="sm"
                      variant="destructive"
                      disabled={busy || trimmed.length === 0}
                      onClick={() => void run(() => cancelDeposit(brandId, deposit.id, trimmed), '입금을 취소하지 못했습니다.')}
                    >
                      입금 취소
                    </Button>
                  </div>
                </div>
              ) : (
                <button type="button" className="text-xs text-red-600 underline" onClick={() => { setCancelling(true); setAdding(false) }}>
                  입금 취소…
                </button>
              )
            )}
            {error && <p className="text-sm text-red-600">{error}</p>}
          </div>
          <div className="mt-3 flex justify-end">
            <Button variant="outline" size="sm" disabled={busy} onClick={() => { reset(); onClose() }}>닫기</Button>
          </div>
        </Dialog.Popup>
      </Dialog.Portal>
    </Dialog.Root>
  )
}
