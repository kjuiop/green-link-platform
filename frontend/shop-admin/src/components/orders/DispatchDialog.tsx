'use client'

import { useState } from 'react'
import { Dialog } from '@base-ui/react/dialog'
import { Button } from '@/components/ui/button'
import { dispatchOrder, fetchDispatchOptions } from '@/lib/api/orderApi'
import {
  DUPLICATE_FIELD_LABEL,
  ONURIM_PROGRESS_LABEL,
  type AdminOrderDetail,
  type AdminOrderItem,
  type DispatchOptions,
  type DispatchVendor,
  type DuplicateField,
} from '@/types/order'

const won = (n: number) => `${n.toLocaleString('ko-KR')}원`
const when = (iso: string) => new Date(iso).toLocaleString('ko-KR', { month: 'numeric', day: 'numeric', hour: '2-digit', minute: '2-digit' })

/** 수주사를 바꾸면 줄마다 미리 고를 상품: 지금 연결된 온우림 상품 → 같은 이름 상품 → 없음 */
function prefill(items: AdminOrderItem[], vendor: DispatchVendor | undefined): Record<number, number | ''> {
  const picks: Record<number, number | ''> = {}
  for (const item of items) {
    const same = vendor?.products.find((p) => p.onurimProductId === item.onurimProductId)
      ?? vendor?.products.find((p) => p.name === item.name)
    picks[item.id] = same ? same.settingId : ''
  }
  return picks
}

/**
 * 직원 접수 주문 온우림 발주 확정(#1107). 수주사 1곳을 고르고 줄마다 그 수주사의 온우림 상품을 고른다.
 * 온우림에는 발주가·수주사 전달 메모(+카드 문구)만 간다 — 판매가·내부 메모는 보내지 않는다.
 * redispatch: 온우림에서 취소된 주문 다시 발주(#1109, 새 참조번호). 진행 중인 비슷한 발주가 있으면 확인해야 발주(T-012).
 */
export function DispatchDialog({ brandId, order, onDone, redispatch = false }: {
  brandId: number
  order: AdminOrderDetail
  onDone: (detail: AdminOrderDetail) => void
  redispatch?: boolean
}) {
  const [open, setOpen] = useState(false)
  const [options, setOptions] = useState<DispatchOptions | null>(null)
  const [vendorId, setVendorId] = useState<number | ''>('')
  const [picks, setPicks] = useState<Record<number, number | ''>>({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [similarAcknowledged, setSimilarAcknowledged] = useState(false)

  const vendor = options?.vendors.find((v) => v.companyId === vendorId)
  const productOf = (itemId: number) => vendor?.products.find((p) => p.settingId === picks[itemId])

  const totals = (() => {
    const sale = order.items.reduce((sum, i) => sum + i.lineAmount, 0)
    let cost = 0
    let complete = vendor !== undefined
    for (const item of order.items) {
      const p = productOf(item.id)
      if (p) cost += p.onurimPrice * item.quantity
      else complete = false
    }
    return { sale, cost, complete }
  })()

  async function load() {
    setOpen(true)
    setOptions(null)
    setVendorId('')
    setPicks({})
    setError('')
    setSimilarAcknowledged(false)
    try {
      const loaded = await fetchDispatchOptions(brandId, order.id)
      setOptions(loaded)
      // 판매 설정 줄의 수주사가 목록에 있으면 그 수주사를 먼저 고른다
      const current = order.items.find((i) => i.onurimProductId !== null)
      const first = loaded.vendors.find((v) => v.products.some((p) => p.onurimProductId === current?.onurimProductId))
      if (first) {
        setVendorId(first.companyId)
        setPicks(prefill(order.items, first))
      }
    } catch (e) {
      setError(e instanceof Error ? e.message : '발주 정보를 불러오지 못했습니다.')
    }
  }

  function chooseVendor(id: number | '') {
    setVendorId(id)
    setPicks(prefill(order.items, options?.vendors.find((v) => v.companyId === id)))
  }

  async function submit() {
    if (busy || !vendor || !totals.complete) return
    if (!window.confirm(`${vendor.name}에 온우림 발주할까요?\n온우림 포인트 ${totals.cost.toLocaleString('ko-KR')}P가 차감돼요.`)) return
    setBusy(true)
    setError('')
    try {
      onDone(await dispatchOrder(brandId, order.id, {
        version: order.version,
        vendorCompanyId: vendor.companyId,
        lines: order.items.map((i) => ({ itemId: i.id, productSettingId: picks[i.id] as number })),
        similarAcknowledged,
      }))
      setOpen(false)
    } catch (e) {
      setError(e instanceof Error ? e.message : '발주하지 못했습니다.')
    } finally {
      setBusy(false)
    }
  }

  const missing = options?.missing ?? []
  const liveSimilar = options?.liveSimilar ?? []
  const blockedBySimilar = liveSimilar.length > 0 && !similarAcknowledged
  const profit = totals.sale - totals.cost
  const title = redispatch ? '온우림 다시 발주' : '온우림 발주'

  return (
    <>
      <Button size="sm" onClick={load}>{redispatch ? '다시 발주' : '발주하기'}</Button>
      <Dialog.Root open={open} onOpenChange={(next) => { if (!next && !busy) setOpen(false) }}>
        <Dialog.Portal>
          <Dialog.Backdrop className="fixed inset-0 z-[60] bg-black/30" />
          <Dialog.Popup className="fixed top-1/2 left-1/2 z-[60] flex max-h-[85vh] w-[calc(100%-2rem)] max-w-2xl -translate-x-1/2 -translate-y-1/2 flex-col rounded-lg bg-white p-4 shadow-xl">
            <Dialog.Title className="text-base font-semibold">{title}</Dialog.Title>
            <Dialog.Description className="mt-1 text-xs text-gray-500">
              배송 지역({order.sido ?? '-'} {order.sigungu ?? ''})에 보낼 수 있는 수주사를 고르고, 상품마다 보낼 온우림 상품을 골라 주세요.
            </Dialog.Description>
            <div className="mt-3 min-h-0 flex-1 space-y-3 overflow-y-auto">
              {options === null && !error && <p className="py-6 text-center text-sm text-gray-400">불러오는 중…</p>}
              {redispatch && (
                <p className="rounded-md bg-gray-50 px-3 py-2 text-xs text-gray-600">
                  온우림에서 취소된 발주({order.onurimOrderNumber})예요. 새 발주번호로 다시 보내고, 이전 발주는 이력에 남아요.
                </p>
              )}
              {liveSimilar.length > 0 && (
                <div className="space-y-2 rounded-md border border-red-300 bg-red-50 px-3 py-2 text-sm text-red-800">
                  <p className="font-medium">이미 발주돼 진행 중인 비슷한 주문이 있어요. 두 곳에서 만들어질 수 있어요.</p>
                  <ul className="space-y-1 text-xs">
                    {liveSimilar.map((l) => (
                      <li key={l.orderId}>
                        <b>{l.orderNo}</b> · 온우림 {l.onurimOrderNumber ?? '-'} · {l.vendorName ?? '수주사 미확인'} ·{' '}
                        {l.progressStatus ? (ONURIM_PROGRESS_LABEL[l.progressStatus]?.label ?? l.progressStatus) : '확인 전'}
                        <br />
                        {when(l.deliveryAt)} · {l.receiverName ?? '-'} · {l.placeName ?? '-'} · {l.itemSummary}
                        <span className="ml-1 text-red-600">
                          (같음: {l.matched.map((m) => DUPLICATE_FIELD_LABEL[m as DuplicateField] ?? m).join(', ')})
                        </span>
                      </li>
                    ))}
                  </ul>
                  <label className="flex items-center gap-2 text-sm">
                    <input
                      type="checkbox"
                      checked={similarAcknowledged}
                      onChange={(e) => setSimilarAcknowledged(e.target.checked)}
                    />
                    중복 제작 위험을 확인했어요
                  </label>
                </div>
              )}
              {missing.length > 0 && (
                <div className="rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-sm text-amber-800">
                  발주 전에 채워 주세요: <b>{missing.join(', ')}</b>
                  <p className="mt-1 text-xs">창을 닫고 [수정]에서 입력한 뒤 다시 발주해 주세요.</p>
                </div>
              )}
              {options !== null && missing.length === 0 && options.vendors.length === 0 && (
                <p className="py-6 text-center text-sm text-gray-500">이 배송 지역에 주문을 받을 수 있는 수주사가 없어요.</p>
              )}
              {options !== null && options.vendors.length > 0 && (
                <>
                  <label className="block text-sm">
                    <span className="text-xs text-gray-500">수주사</span>
                    <select
                      className="mt-1 block w-full rounded-md border border-gray-200 px-2 py-1.5 text-sm"
                      value={vendorId}
                      onChange={(e) => chooseVendor(e.target.value === '' ? '' : Number(e.target.value))}
                    >
                      <option value="">수주사 선택</option>
                      {options.vendors.map((v) => (
                        <option key={v.companyId} value={v.companyId}>{v.name} (상품 {v.products.length}개)</option>
                      ))}
                    </select>
                  </label>
                  <table className="w-full text-sm">
                    <thead>
                      <tr className="text-left text-xs text-gray-400">
                        <th className="py-1.5 font-normal">주문 상품</th>
                        <th className="py-1.5 font-normal">보낼 온우림 상품</th>
                        <th className="py-1.5 pl-3 text-right font-normal">판매가</th>
                        <th className="py-1.5 pl-3 text-right font-normal">발주가</th>
                      </tr>
                    </thead>
                    <tbody>
                      {order.items.map((item) => {
                        const p = productOf(item.id)
                        return (
                          <tr key={item.id} className="border-t border-gray-100 align-top">
                            <td className="py-2 pr-2">
                              {item.name}{item.spec ? ` · ${item.spec}` : ''}
                              <span className="ml-1 text-xs text-gray-500">× {item.quantity}</span>
                            </td>
                            <td className="py-2 pr-2">
                              <select
                                className="block w-full rounded-md border border-gray-200 px-2 py-1 text-sm disabled:bg-gray-50"
                                value={picks[item.id] ?? ''}
                                disabled={!vendor}
                                onChange={(e) => setPicks((prev) => ({
                                  ...prev,
                                  [item.id]: e.target.value === '' ? '' : Number(e.target.value),
                                }))}
                              >
                                <option value="">상품 선택</option>
                                {vendor?.products.map((x) => (
                                  <option key={x.settingId} value={x.settingId}>
                                    {x.category ? `[${x.category}] ` : ''}{x.name} · {won(x.onurimPrice)}
                                  </option>
                                ))}
                              </select>
                            </td>
                            <td className="py-2 pl-3 text-right whitespace-nowrap">{won(item.lineAmount)}</td>
                            <td className="py-2 pl-3 text-right whitespace-nowrap">{p ? won(p.onurimPrice * item.quantity) : '-'}</td>
                          </tr>
                        )
                      })}
                    </tbody>
                    <tfoot>
                      <tr className="border-t border-gray-200 font-medium">
                        <td className="py-2" colSpan={2}>합계</td>
                        <td className="py-2 pl-3 text-right whitespace-nowrap">{won(totals.sale)}</td>
                        <td className="py-2 pl-3 text-right whitespace-nowrap">{totals.complete ? won(totals.cost) : '-'}</td>
                      </tr>
                      {totals.complete && (
                        <tr>
                          <td className="py-1 text-xs text-gray-500" colSpan={3}>이익 (판매가 − 발주가, 조정금액 제외)</td>
                          <td className={`py-1 text-right whitespace-nowrap ${profit < 0 ? 'text-red-600' : 'text-green-700'}`}>
                            {profit < 0 ? '−' : ''}{won(Math.abs(profit))}
                          </td>
                        </tr>
                      )}
                    </tfoot>
                  </table>
                </>
              )}
              {error && <p className="text-sm text-red-600">{error}</p>}
            </div>
            <p className="mt-3 text-[11px] text-gray-400">
              온우림에는 발주가와 수주사 전달 메모(카드 문구 포함)만 보내요. 판매가·내부 메모는 보내지 않아요.
              발주가만큼 온우림 포인트가 차감돼요.
            </p>
            <div className="mt-3 flex justify-end gap-2">
              <Dialog.Close render={<Button size="sm" variant="outline" disabled={busy} />}>닫기</Dialog.Close>
              <Button size="sm" disabled={busy || !totals.complete || missing.length > 0 || blockedBySimilar} onClick={submit}>
                {busy ? '발주 중…' : redispatch ? '다시 발주 확정' : '발주 확정'}
              </Button>
            </div>
          </Dialog.Popup>
        </Dialog.Portal>
      </Dialog.Root>
    </>
  )
}
