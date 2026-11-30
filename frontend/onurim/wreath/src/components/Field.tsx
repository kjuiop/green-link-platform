import type { ReactNode } from 'react'

export const inputClass =
  'w-full rounded-xl border border-gray-300 bg-white px-3.5 py-3 text-base outline-none placeholder:text-gray-400 focus:border-brand-500 focus:ring-2 focus:ring-brand-100 disabled:bg-gray-50'

interface FieldProps {
  label: string
  children: ReactNode
  error?: string
  hint?: string
  attention?: boolean
}

export function Field({ label, children, error, hint, attention }: FieldProps) {
  return (
    <div className={attention ? 'rounded-xl bg-amber-50 p-2.5 ring-1 ring-amber-200' : undefined}>
      <label className="mb-1.5 flex items-center justify-between text-sm font-medium text-gray-800 lg:text-base">
        <span>{label}</span>
        {attention && <span className="text-xs font-normal text-amber-700">확인해 주세요</span>}
      </label>
      {children}
      {hint && !error && <p className="mt-1 text-xs text-gray-500 lg:text-sm">{hint}</p>}
      {error && <p className="mt-1 text-xs text-red-600 lg:text-sm">{error}</p>}
    </div>
  )
}

interface ChipsProps<T extends string> {
  options: { value: T; label: string }[]
  value: T
  onChange: (value: T) => void
  label: string
}

export function Chips<T extends string>({ options, value, onChange, label }: ChipsProps<T>) {
  return (
    <div role="radiogroup" aria-label={label} className="flex flex-wrap gap-2">
      {options.map((option) => (
        <button
          key={option.value}
          type="button"
          role="radio"
          aria-checked={option.value === value}
          onClick={() => onChange(option.value)}
          className={`rounded-full border px-3.5 py-2 text-sm font-medium lg:px-4 lg:text-base ${
            option.value === value
              ? 'border-brand-600 bg-brand-600 text-white'
              : 'border-gray-300 bg-white text-gray-700'
          }`}
        >
          {option.label}
        </button>
      ))}
    </div>
  )
}
