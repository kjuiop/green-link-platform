import { Flower2, Phone } from 'lucide-react'
import { formatPrice } from '@/lib/format'
import type { Product, Vendor } from '@/types/wreath'

interface VendorCardProps {
  vendor: Vendor
  products: Product[]
  selectedProductId: string | null
  onSelect: (vendor: Vendor, product: Product) => void
}

export function VendorCard({ vendor, products, selectedProductId, onSelect }: VendorCardProps) {
  return (
    <section className="rounded-2xl border border-gray-200 bg-white p-4">
      <div className="flex items-start justify-between gap-3">
        <div>
          <h2 className="text-base font-bold">{vendor.name}</h2>
          <p className="mt-0.5 flex items-center gap-1 text-xs text-gray-500">
            <Phone className="size-3" aria-hidden />
            {vendor.phone}
          </p>
        </div>
        <p className="shrink-0 text-sm text-gray-500">
          <span className="font-semibold text-brand-700">{formatPrice(vendor.minPrice)}</span>부터
        </p>
      </div>

      {products.length === 0 ? (
        <p className="mt-3 text-sm text-gray-400">선택한 종류의 상품이 없어요.</p>
      ) : (
        <ul className="mt-3 divide-y divide-gray-100">
          {products.map((product) => {
            const selected = product.id === selectedProductId
            return (
              <li key={product.id} className="flex items-center gap-3 py-3">
                <div className="flex size-14 shrink-0 items-center justify-center rounded-xl bg-brand-50 text-brand-500">
                  <Flower2 className="size-6" aria-hidden />
                </div>
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-medium">{product.name}</p>
                  <p className="text-sm font-semibold">{formatPrice(product.price)}</p>
                </div>
                <button
                  type="button"
                  onClick={() => onSelect(vendor, product)}
                  aria-pressed={selected}
                  className={`shrink-0 rounded-full px-4 py-2 text-sm font-semibold ${
                    selected ? 'bg-brand-600 text-white' : 'border border-brand-600 text-brand-700'
                  }`}
                >
                  {selected ? '선택됨' : '선택'}
                </button>
              </li>
            )
          })}
        </ul>
      )}
    </section>
  )
}
