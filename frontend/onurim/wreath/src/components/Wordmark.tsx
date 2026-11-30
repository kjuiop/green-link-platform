import { BRAND_NAME, BRAND_PARTS } from '@/lib/brand'

export function Wordmark({ className = 'text-lg' }: { className?: string }) {
  return (
    <span aria-label={BRAND_NAME} className={`tracking-tight ${className}`}>
      <span aria-hidden className="font-extrabold text-brand-700">
        {BRAND_PARTS[0]}
      </span>{' '}
      <span aria-hidden className="font-medium text-gray-800">
        {BRAND_PARTS[1]}
      </span>
    </span>
  )
}
