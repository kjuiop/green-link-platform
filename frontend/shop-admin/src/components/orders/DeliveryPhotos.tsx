'use client'

import { useEffect, useState } from 'react'
import { createPortal } from 'react-dom'
import { fetchDeliveryPhotos } from '@/lib/api/orderApi'
import type { DeliveryPhoto } from '@/types/order'

const TYPE_LABEL: Record<string, string> = { SITE: '현장', STORE: '매장' }

type State = { key: string; photos: DeliveryPhoto[] | null; error: string | null }

/**
 * 주문 상세의 온우림 배송완료 사진(#1123, T-011). 사진은 온우림에서 바로 읽는다(shop 에 저장하지 않음).
 * refreshKey(온우림 확인 시각·상태)가 바뀌면 다시 읽는다.
 */
export function DeliveryPhotos({ brandId, orderId, refreshKey }: { brandId: number; orderId: number; refreshKey: string }) {
  const key = `${brandId}-${orderId}-${refreshKey}`
  const [state, setState] = useState<State | null>(null)
  const [retry, setRetry] = useState(0)
  const [open, setOpen] = useState<DeliveryPhoto | null>(null)

  useEffect(() => {
    let cancelled = false
    fetchDeliveryPhotos(brandId, orderId)
      .then((photos) => { if (!cancelled) setState({ key, photos, error: null }) })
      .catch((e: unknown) => {
        if (!cancelled) setState({ key, photos: null, error: e instanceof Error ? e.message : '배송사진을 불러오지 못했어요.' })
      })
    return () => { cancelled = true }
  }, [brandId, orderId, key, retry])

  useEffect(() => {
    if (!open) return
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') setOpen(null) }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [open])

  const current = state?.key === key ? state : null

  return (
    <div className="mt-2">
      <p className="text-gray-700">배송사진</p>
      {!current && <p className="mt-1 text-xs text-gray-400">불러오는 중…</p>}
      {current?.error && (
        <p className="mt-1 text-xs text-red-600">
          {current.error}{' '}
          <button type="button" className="underline" onClick={() => setRetry((n) => n + 1)}>
            다시 불러오기
          </button>
        </p>
      )}
      {current?.photos && current.photos.length === 0 && (
        <p className="mt-1 text-xs text-gray-400">아직 배송사진이 없어요</p>
      )}
      {current?.photos && current.photos.length > 0 && (
        <div className="mt-1 grid grid-cols-4 gap-2">
          {current.photos.map((p) => (
            <button
              key={p.id}
              type="button"
              className="relative aspect-square overflow-hidden rounded border border-gray-200 bg-white"
              onClick={() => setOpen(p)}
              aria-label={`배송사진 ${TYPE_LABEL[p.type] ?? ''} 크게 보기`}
            >
              {/* eslint-disable-next-line @next/next/no-img-element -- 온우림 S3 공개 주소, next/image 도메인 설정 없이 그대로 띄운다 */}
              <img src={p.url} alt="배송사진" className="h-full w-full object-cover" loading="lazy" />
              <span className="absolute left-1 top-1 rounded bg-black/60 px-1 text-[10px] text-white">
                {TYPE_LABEL[p.type] ?? p.type}
              </span>
              {p.sentToCustomer && (
                <span className="absolute right-1 top-1 rounded bg-green-600 px-1 text-[10px] text-white">고객 발송</span>
              )}
            </button>
          ))}
        </div>
      )}
      {open && typeof document !== 'undefined' && createPortal(
        <div role="dialog" aria-modal="true" aria-label="배송사진 크게 보기" className="fixed inset-0 z-50 overflow-y-auto bg-black/80" onClick={() => setOpen(null)}>
          <div className="flex min-h-full items-center justify-center p-4">
            <div className="max-w-3xl" onClick={(e) => e.stopPropagation()}>
              {/* eslint-disable-next-line @next/next/no-img-element */}
              <img src={open.url} alt="배송사진 크게 보기" className="max-h-[80vh] w-auto rounded" />
              <div className="mt-2 flex items-center justify-between text-sm text-white">
                <span>
                  {TYPE_LABEL[open.type] ?? open.type}
                  {open.sentToCustomer ? ' · 고객 발송' : ''}
                  {open.uploadedAt ? ` · ${open.uploadedAt.replace('T', ' ').slice(0, 16)}` : ''}
                </span>
                <span className="flex gap-3">
                  <a href={open.url} target="_blank" rel="noopener noreferrer" className="underline">원본 열기</a>
                  <button type="button" className="underline" onClick={() => setOpen(null)}>닫기</button>
                </span>
              </div>
            </div>
          </div>
        </div>,
        document.body,
      )}
    </div>
  )
}
