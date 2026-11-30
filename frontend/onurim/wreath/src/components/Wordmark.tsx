import { BRAND_PARTS } from '@/lib/brand'

export function Wordmark({ className = 'text-lg' }: { className?: string }) {
  return (
    <span className={`tracking-tight ${className}`}>
      <span className="font-extrabold text-brand-700">{BRAND_PARTS[0]}</span>{' '}
      <span className="font-medium text-gray-800">{BRAND_PARTS[1]}</span>
    </span>
  )
}
