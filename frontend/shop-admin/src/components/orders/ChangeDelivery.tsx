'use client'

import { useState } from 'react'
import { Dialog } from '@base-ui/react/dialog'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { changeOrderDelivery } from '@/lib/api/orderApi'
import { deliveryPlace } from '@/lib/deliveryPlace'
import type { AdminOrderDetail } from '@/types/order'

/** 발주된 주문에서 배송지를 고칠 수 있나(#1196): 온우림 발주 중, 배송완료·취소 전. 서버·온우림이 최종 판단 */
export function canChangeDelivery(d: AdminOrderDetail): boolean {
  return d.status === 'ORDERED' && d.orderStatus !== 'CANCELLED'
    && d.onurimStatus !== 'DELIVERED' && d.onurimStatus !== 'CANCELLED'
}

/**
 * 발주된 주문 배송지·빈소/호실 수정(#1196). 온우림 주문서에 먼저 반영하고(주문 수정 이력, 수락된 주문은 꽃집에 팩스 재발송),
 * 성공하면 shop 주문에도 저장한다. 꽃집이 이미 수락한 주문이면 전화로도 알리도록 안내한다.
 */
export function ChangeDelivery({ brandId, detail, onDone }: {
  brandId: number
  detail: AdminOrderDetail
  onDone: (next: AdminOrderDetail, vendorAccepted: boolean) => void
}) {
  const [open, setOpen] = useState(false)
  const [place, setPlace] = useState('')
  const [addressDetail, setAddressDetail] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const accepted = detail.onurimStatus === 'ACCEPTED'

  function start() {
    setPlace(deliveryPlace(detail.placeName, detail.deliveryAddress))
    setAddressDetail(detail.deliveryAddressDetail ?? '')
    setError('')
    setOpen(true)
  }

  async function save() {
    if (busy) return
    if (!place.trim()) {
      setError('배송지를 적어 주세요.')
      return
    }
    setBusy(true)
    setError('')
    try {
      const result = await changeOrderDelivery(brandId, detail.id, place.trim(), addressDetail.trim(), detail.version)
      onDone(result.order, result.changes.length > 0 && result.vendorAccepted)
      setOpen(false)
    } catch (e) {
      setError(e instanceof Error ? e.message : '배송지를 바꾸지 못했습니다.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <Button size="sm" variant="outline" className="ml-2 h-6 px-2 text-xs" onClick={start}>
        배송지 수정
      </Button>
      <Dialog.Root open={open} onOpenChange={(next) => { if (!next && !busy) setOpen(false) }}>
        <Dialog.Portal>
          <Dialog.Backdrop className="fixed inset-0 z-[60] bg-black/30" />
          <Dialog.Popup className="fixed top-1/2 left-1/2 z-[60] flex max-h-[85vh] w-[calc(100%-2rem)] max-w-md -translate-x-1/2 -translate-y-1/2 flex-col overflow-y-auto rounded-lg bg-white p-4 shadow-xl">
            <Dialog.Title className="text-base font-semibold">배송지 수정</Dialog.Title>
            <Dialog.Description className="mt-1 text-xs text-gray-500">
              온우림 주문서({detail.onurimOrderNumber ?? '발주된 주문'})의 배송지도 함께 바뀌어요. 상품·금액은 그대로예요.
            </Dialog.Description>
            {accepted && (
              <p role="alert" className="mt-3 rounded-md bg-amber-50 px-3 py-2 text-sm text-amber-800">
                꽃집이 이미 수락한 주문이에요. 저장하면 온우림이 꽃집에 주문서 팩스를 다시 보내지만,
                <strong className="font-semibold"> 꽃집에 전화로도 꼭 알려 주세요.</strong>
              </p>
            )}
            <label className="mt-3 block text-sm font-medium" htmlFor="change-delivery-place">배송지</label>
            <Input id="change-delivery-place" className="mt-1" value={place} maxLength={200}
              placeholder="장소명·주소 (예: 강남성모병원 장례식장)" onChange={(e) => setPlace(e.target.value)} />
            <label className="mt-3 block text-sm font-medium" htmlFor="change-delivery-detail">빈소·호실</label>
            <Input id="change-delivery-detail" className="mt-1" value={addressDetail} maxLength={200}
              placeholder="예: 3호실" onChange={(e) => setAddressDetail(e.target.value)} />
            {error && <p role="alert" className="mt-3 text-sm text-red-600">{error}</p>}
            <div className="mt-4 flex justify-end gap-2">
              <Button variant="outline" size="sm" disabled={busy} onClick={() => setOpen(false)}>닫기</Button>
              <Button size="sm" disabled={busy} onClick={save}>{busy ? '반영 중…' : '저장'}</Button>
            </div>
          </Dialog.Popup>
        </Dialog.Portal>
      </Dialog.Root>
    </>
  )
}
