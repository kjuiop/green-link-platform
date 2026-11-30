'use client'

import { useEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { ChevronLeft, ChevronRight, X } from 'lucide-react'
import { PhotoTile, formatDeliveredAt } from '@/components/PhotoTile'
import type { VendorPhoto } from '@/types/wreath'

interface VendorPhotoGalleryProps {
  vendorName: string
  photos: VendorPhoto[]
  startIndex: number
  onClose: () => void
}

export function VendorPhotoGallery({ vendorName, photos, startIndex, onClose }: VendorPhotoGalleryProps) {
  const [index, setIndex] = useState(startIndex)
  const closeRef = useRef<HTMLButtonElement>(null)
  const total = photos.length
  const photo = photos[index]

  useEffect(() => {
    function onKeyDown(e: KeyboardEvent) {
      if (e.key === 'Escape') onClose()
      else if (e.key === 'ArrowLeft') setIndex((i) => (i - 1 + total) % total)
      else if (e.key === 'ArrowRight') setIndex((i) => (i + 1) % total)
    }
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    window.addEventListener('keydown', onKeyDown)
    closeRef.current?.focus()
    return () => {
      document.body.style.overflow = previousOverflow
      window.removeEventListener('keydown', onKeyDown)
    }
  }, [onClose, total])

  const navButton = 'flex size-10 items-center justify-center rounded-full bg-white/90 text-gray-700 shadow'

  return createPortal(
    <div className="fixed inset-0 z-50 overflow-y-auto bg-black/70">
      <div
        className="flex min-h-full items-center justify-center p-4"
        onClick={(e) => {
          if (e.target === e.currentTarget) onClose()
        }}
      >
        <div
          role="dialog"
          aria-modal="true"
          aria-label={`${vendorName} 최근 배송 사진`}
          className="relative w-full max-w-lg rounded-2xl bg-white p-4"
        >
          <div className="mb-3 flex items-center justify-between gap-2">
            <h2 className="truncate text-base font-bold">{vendorName} 최근 배송 사진</h2>
            <button
              ref={closeRef}
              type="button"
              onClick={onClose}
              aria-label="닫기"
              className="flex size-9 shrink-0 items-center justify-center rounded-full text-gray-500"
            >
              <X className="size-5" aria-hidden />
            </button>
          </div>

          <div className="relative aspect-square overflow-hidden rounded-xl">
            <PhotoTile photo={photo} iconClass="size-16" />
            {total > 1 && (
              <>
                <button
                  type="button"
                  onClick={() => setIndex((i) => (i - 1 + total) % total)}
                  aria-label="이전 사진"
                  className={`${navButton} absolute left-2 top-1/2 -translate-y-1/2`}
                >
                  <ChevronLeft className="size-5" aria-hidden />
                </button>
                <button
                  type="button"
                  onClick={() => setIndex((i) => (i + 1) % total)}
                  aria-label="다음 사진"
                  className={`${navButton} absolute right-2 top-1/2 -translate-y-1/2`}
                >
                  <ChevronRight className="size-5" aria-hidden />
                </button>
              </>
            )}
          </div>

          <div className="mt-3 flex items-center justify-between text-sm">
            <p className="min-w-0 truncate">
              <span className="font-medium">{photo.productName}</span>
              <span className="text-gray-500"> · {formatDeliveredAt(photo.deliveredAt)} 배송</span>
            </p>
            <p className="shrink-0 text-gray-400" aria-live="polite">
              {index + 1} / {total}
            </p>
          </div>
        </div>
      </div>
    </div>,
    document.body,
  )
}
