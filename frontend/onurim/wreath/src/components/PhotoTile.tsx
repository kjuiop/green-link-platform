import { Flower, Flower2, Wheat } from 'lucide-react'
import type { ProductCategory, VendorPhoto } from '@/types/wreath'

const TILE_STYLE: Record<ProductCategory, { box: string; Icon: typeof Flower2 }> = {
  MEMORIAL: { box: 'bg-slate-200 text-slate-500', Icon: Flower2 },
  ANNIVERSARY: { box: 'bg-rose-100 text-rose-400', Icon: Flower2 },
  RICE_WREATH: { box: 'bg-amber-100 text-amber-500', Icon: Wheat },
  FLOWER: { box: 'bg-brand-100 text-brand-500', Icon: Flower },
}

export function formatDeliveredAt(value: string): string {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return new Intl.DateTimeFormat('ko-KR', { month: 'long', day: 'numeric' }).format(date)
}

export function PhotoTile({ photo, iconClass = 'size-6' }: { photo: VendorPhoto; iconClass?: string }) {
  if (photo.imageUrl) {
    // eslint-disable-next-line @next/next/no-img-element
    return <img src={photo.imageUrl} alt={`${photo.productName} 배송 사진`} className="size-full object-cover" />
  }
  const { box, Icon } = TILE_STYLE[photo.category]
  return (
    <div className={`flex size-full items-center justify-center ${box}`} role="img" aria-label={`${photo.productName} 배송 사진`}>
      <Icon className={iconClass} aria-hidden />
    </div>
  )
}
