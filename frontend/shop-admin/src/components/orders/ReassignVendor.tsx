'use client'

import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { fetchVendorCandidates, reassignOrder } from '@/lib/api/orderApi'
import type { AdminOrderDetail, VendorCandidate } from '@/types/order'

const won = (n: number) => `${n.toLocaleString('ko-KR')}원`

function differenceText(diff: number) {
  if (diff === 0) return <span className="text-gray-500">같음</span>
  return diff > 0
    ? <span className="text-red-600">+{won(diff)}</span>
    : <span className="text-green-700">−{won(-diff)}</span>
}

/**
 * 온우림에서 수주거절된 주문을 다른 수주사로 다시 발주(#1072).
 * 금액은 발주사가 온우림에 내는 상품 금액(수수료 포함) — 수주사마다 다르다. 재발주하면 그 금액만큼 온우림 포인트가 차감된다.
 */
export function ReassignVendor({ brandId, orderId, onDone }: {
  brandId: number
  orderId: number
  onDone: (detail: AdminOrderDetail) => void
}) {
  const [open, setOpen] = useState(false)
  const [candidates, setCandidates] = useState<VendorCandidate[] | null>(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function load() {
    setOpen(true)
    setCandidates(null)
    setError('')
    try {
      setCandidates(await fetchVendorCandidates(brandId, orderId))
    } catch (e) {
      setError(e instanceof Error ? e.message : '수주사 목록을 불러오지 못했습니다.')
    }
  }

  async function choose(c: VendorCandidate) {
    if (busy) return
    if (!window.confirm(`${c.companyName}(으)로 다시 발주할까요?\n온우림 포인트 ${c.totalAmount.toLocaleString('ko-KR')}P가 차감돼요.`)) return
    setBusy(true)
    setError('')
    try {
      onDone(await reassignOrder(brandId, orderId, c.companyId, c.totalAmount))
      setOpen(false)
    } catch (e) {
      setError(e instanceof Error ? e.message : '다시 발주하지 못했습니다.')
      // 금액이 바뀌었거나 수주사 상태가 달라졌을 수 있어 목록을 새로 읽는다
      fetchVendorCandidates(brandId, orderId).then(setCandidates).catch(() => {})
    } finally {
      setBusy(false)
    }
  }

  if (!open) {
    return (
      <Button size="sm" variant="outline" className="mt-2" onClick={load}>
        다른 수주사로 재발주
      </Button>
    )
  }

  return (
    <div className="mt-2 rounded-md border border-gray-200 bg-white p-2">
      <div className="mb-1 flex items-center justify-between">
        <p className="text-xs font-medium text-gray-600">같은 상품을 이 배송 지역에 보낼 수 있는 수주사</p>
        <button type="button" className="text-xs text-gray-400 hover:text-gray-600" onClick={() => setOpen(false)}>닫기</button>
      </div>
      {candidates === null && !error && <p className="py-2 text-xs text-gray-400">불러오는 중…</p>}
      {candidates !== null && candidates.length === 0 && (
        <p className="py-2 text-xs text-gray-500">이 지역에 같은 상품을 받을 수 있는 다른 수주사가 없어요.</p>
      )}
      {candidates !== null && candidates.length > 0 && (
        <table className="w-full text-xs">
          <thead>
            <tr className="text-left text-gray-400">
              <th className="py-1 font-normal">수주사</th>
              <th className="py-1 text-right font-normal">상품 금액</th>
              <th className="py-1 text-right font-normal">처음보다</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {candidates.map((c) => (
              <tr key={c.companyId} className="border-t border-gray-100">
                <td className="py-1.5">{c.companyName}</td>
                <td className="py-1.5 text-right">{won(c.totalAmount)}</td>
                <td className="py-1.5 text-right">{differenceText(c.difference)}</td>
                <td className="py-1.5 pl-2 text-right">
                  <Button size="sm" variant="outline" className="h-6 px-2 text-xs" disabled={busy} onClick={() => choose(c)}>
                    선택
                  </Button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
      {error && <p className="mt-1 text-xs text-red-600">{error}</p>}
      <p className="mt-1 text-[11px] text-gray-400">상품 금액은 수주사 수수료를 포함한 온우림 결제 금액이에요. 고객 결제 금액은 바뀌지 않아요.</p>
    </div>
  )
}
