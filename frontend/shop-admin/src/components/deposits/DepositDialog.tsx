'use client'

import { useState } from 'react'
import { Dialog } from '@base-ui/react/dialog'
import { CustomerPicker } from '@/components/customers/CustomerPicker'
import { Button } from '@/components/ui/button'
import { registerDeposit } from '@/lib/api/depositApi'
import { DEPOSIT_AMOUNT_MAX, DEPOSIT_METHOD_LABEL, type Deposit, type DepositMethod } from '@/types/deposit'
import { AllocationEditor, autoFill, toInputs, type AllocationTarget } from './AllocationEditor'
import { amountOf, errorMessage, today, won } from './depositFormat'

const FIELD = 'h-9 w-full rounded-md border border-gray-200 bg-white px-2 text-sm'

interface Props {
  brandId: number
  /** 주문 상세에서 열면 그 주문 하나에만 배분(금액 기본값 = 미수금) */
  fixedOrder?: AllocationTarget
  /** 처음 고른 고객(주문 상세: 주문 고객) */
  initialCustomer?: { id: number; name: string } | null
  label?: string
  onSaved: (deposit: Deposit) => void
}

/**
 * 입금 등록(#1113). 고객을 고르면 그 고객의 미수 주문이 오래된 순으로 나오고,
 * 금액을 넣고 [자동 채우기]를 누르면 오래된 주문부터 채운다. 남은 돈은 미배분으로 입금에 남는다.
 */
export function DepositDialog({ brandId, fixedOrder, initialCustomer = null, label = '입금 등록', onSaved }: Props) {
  const [open, setOpen] = useState(false)
  const [customer, setCustomer] = useState<{ id: number; name: string } | null>(initialCustomer)
  const [receivedOn, setReceivedOn] = useState(today)
  const [method, setMethod] = useState<DepositMethod>('TRANSFER')
  const [amount, setAmount] = useState('')
  const [depositorName, setDepositorName] = useState('')
  const [memo, setMemo] = useState('')
  const [values, setValues] = useState<Record<number, string>>({})
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  function start() {
    setCustomer(initialCustomer)
    setReceivedOn(today())
    setMethod('TRANSFER')
    const first = fixedOrder ? String(fixedOrder.outstanding) : ''
    setAmount(first)
    setDepositorName(initialCustomer?.name ?? '')
    setMemo('')
    setValues(fixedOrder ? autoFill([fixedOrder], fixedOrder.outstanding) : {})
    setError('')
    setOpen(true)
  }

  const value = amountOf(amount)
  const allocated = Object.values(values).reduce((s, v) => s + amountOf(v), 0)
  const canSave = !busy && value > 0 && value <= DEPOSIT_AMOUNT_MAX && receivedOn !== '' && receivedOn <= today()
    && allocated <= value

  async function save() {
    if (!canSave) return
    setBusy(true)
    setError('')
    try {
      const saved = await registerDeposit(brandId, {
        customerId: customer?.id ?? null,
        receivedOn,
        method,
        amount: value,
        depositorName: depositorName.trim(),
        memo: memo.trim(),
        allocations: toInputs(values),
      })
      setOpen(false)
      onSaved(saved)
    } catch (e) {
      setError(errorMessage(e, '입금을 등록하지 못했습니다.'))
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <Button size="sm" onClick={start}>{label}</Button>
      <Dialog.Root open={open} onOpenChange={(next) => { if (!next && !busy) setOpen(false) }}>
        <Dialog.Portal>
          <Dialog.Backdrop className="fixed inset-0 z-[60] bg-black/30" />
          <Dialog.Popup className="fixed top-1/2 left-1/2 z-[60] flex max-h-[90vh] w-[calc(100%-2rem)] max-w-lg -translate-x-1/2 -translate-y-1/2 flex-col rounded-lg bg-white p-4 shadow-xl">
            <Dialog.Title className="text-base font-semibold">입금 등록</Dialog.Title>
            <Dialog.Description className="mt-1 text-xs text-gray-500">
              {fixedOrder ? `${fixedOrder.orderNo} 주문에 바로 적용해요.` : '고객을 고르면 그 고객의 미수 주문에 나눠 적용할 수 있어요. 남은 돈은 미배분으로 남아요.'}
            </Dialog.Description>
            <div className="mt-3 min-h-0 flex-1 space-y-3 overflow-y-auto pr-1">
              {!fixedOrder && (
                <div className="space-y-1">
                  <span className="text-xs text-gray-500">고객(모르면 비워 두세요)</span>
                  {customer ? (
                    <div className="flex items-center justify-between rounded-md border border-gray-200 px-3 py-2 text-sm">
                      <span>{customer.name}</span>
                      <button type="button" className="text-xs text-blue-600 underline" onClick={() => { setCustomer(null); setValues({}) }}>
                        바꾸기
                      </button>
                    </div>
                  ) : (
                    <CustomerPicker
                      brandId={brandId}
                      label="고객 검색"
                      onPick={(c) => {
                        setCustomer(c)
                        setValues({})
                        if (!depositorName.trim()) setDepositorName(c.name)
                      }}
                    />
                  )}
                </div>
              )}
              <div className="grid grid-cols-2 gap-2">
                <label className="block text-sm">
                  <span className="text-xs text-gray-500">입금일</span>
                  <input type="date" aria-label="입금일" className={FIELD} max={today()} value={receivedOn} onChange={(e) => setReceivedOn(e.target.value)} />
                </label>
                <label className="block text-sm">
                  <span className="text-xs text-gray-500">수단</span>
                  <select aria-label="입금 수단" className={FIELD} value={method} onChange={(e) => setMethod(e.target.value as DepositMethod)}>
                    {(Object.keys(DEPOSIT_METHOD_LABEL) as DepositMethod[]).map((m) => (
                      <option key={m} value={m}>{DEPOSIT_METHOD_LABEL[m]}</option>
                    ))}
                  </select>
                </label>
                <label className="block text-sm">
                  <span className="text-xs text-gray-500">입금액</span>
                  <input
                    aria-label="입금액"
                    inputMode="numeric"
                    className={`${FIELD} text-right`}
                    value={amount}
                    placeholder="0"
                    onChange={(e) => setAmount(e.target.value.replace(/[^\d]/g, ''))}
                  />
                </label>
                <label className="block text-sm">
                  <span className="text-xs text-gray-500">입금자명</span>
                  <input aria-label="입금자명" maxLength={50} className={FIELD} value={depositorName} onChange={(e) => setDepositorName(e.target.value)} />
                </label>
              </div>
              <label className="block text-sm">
                <span className="text-xs text-gray-500">메모</span>
                <input aria-label="입금 메모" maxLength={500} className={FIELD} value={memo} onChange={(e) => setMemo(e.target.value)} />
              </label>
              <div>
                <p className="mb-1 text-sm font-medium">주문에 배분</p>
                <AllocationEditor
                  brandId={brandId}
                  customerId={customer?.id ?? null}
                  budget={value}
                  fixed={fixedOrder}
                  values={values}
                  onChange={setValues}
                />
              </div>
              {value > DEPOSIT_AMOUNT_MAX && <p className="text-xs text-red-600">입금액은 {won(DEPOSIT_AMOUNT_MAX)}까지예요.</p>}
              {receivedOn > today() && <p className="text-xs text-red-600">입금일은 오늘까지 고를 수 있어요.</p>}
              {error && <p className="text-sm text-red-600">{error}</p>}
            </div>
            <div className="mt-3 flex justify-end gap-2">
              <Button variant="outline" size="sm" disabled={busy} onClick={() => setOpen(false)}>닫기</Button>
              <Button size="sm" disabled={!canSave} onClick={save}>{busy ? '등록 중…' : '등록'}</Button>
            </div>
          </Dialog.Popup>
        </Dialog.Portal>
      </Dialog.Root>
    </>
  )
}
