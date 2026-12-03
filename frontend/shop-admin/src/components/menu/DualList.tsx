'use client'

import { useState } from 'react'
import { ChevronRight } from 'lucide-react'
import { cn } from '@/lib/utils'

interface DualListProps<T extends string> {
  label: string
  hint?: string
  all: T[]
  labels: Record<T, string>
  value: T[]
  onChange: (next: T[]) => void
  lockedValues?: T[]
  disabled?: boolean
}

export function DualList<T extends string>({
  label, hint, all, labels, value, onChange, lockedValues = [], disabled = false,
}: DualListProps<T>) {
  const [inactiveSelected, setInactiveSelected] = useState<T | null>(null)
  const [activeSelected, setActiveSelected] = useState<T | null>(null)
  const inactive = all.filter((v) => !value.includes(v))
  const active = all.filter((v) => value.includes(v))
  const canExclude = !disabled && activeSelected !== null && !lockedValues.includes(activeSelected)

  function include() {
    if (!inactiveSelected || disabled) return
    onChange([...value, inactiveSelected])
    setInactiveSelected(null)
  }

  function exclude() {
    if (!activeSelected || !canExclude) return
    onChange(value.filter((v) => v !== activeSelected))
    setActiveSelected(null)
  }

  return (
    <div className="space-y-2">
      <label className="block text-xs font-medium text-gray-500">{label}</label>
      {hint && <p className="text-xs text-gray-400">{hint}</p>}
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
        <div className="flex-1">
          <p className="mb-1 text-center text-xs text-gray-400">비활성</p>
          <div className="h-28 overflow-y-auto rounded-md border bg-gray-50">
            {inactive.map((item) => (
              <div
                key={item}
                onClick={() => { setInactiveSelected(item); setActiveSelected(null) }}
                className={cn(
                  'cursor-pointer px-3 py-2 text-sm transition-colors',
                  inactiveSelected === item
                    ? 'bg-green-50 font-medium text-green-700'
                    : 'text-gray-500 hover:bg-gray-100',
                )}
              >
                {labels[item]}
              </div>
            ))}
          </div>
        </div>

        <div className="flex flex-row justify-center gap-1.5 sm:flex-col">
          <button
            type="button"
            onClick={include}
            disabled={disabled || !inactiveSelected}
            className="flex h-7 w-7 items-center justify-center rounded border bg-white text-gray-500 hover:bg-gray-50 disabled:opacity-30"
            title="추가"
          >
            <ChevronRight className="h-4 w-4 rotate-90 sm:rotate-0" />
          </button>
          <button
            type="button"
            onClick={exclude}
            disabled={!canExclude}
            className="flex h-7 w-7 items-center justify-center rounded border bg-white text-gray-500 hover:bg-gray-50 disabled:opacity-30"
            title="제거"
          >
            <ChevronRight className="h-4 w-4 -rotate-90 sm:rotate-180" />
          </button>
        </div>

        <div className="flex-1">
          <p className="mb-1 text-center text-xs text-gray-400">활성</p>
          <div className="h-28 overflow-y-auto rounded-md border bg-gray-50">
            {active.map((item) => (
              <div
                key={item}
                onClick={() => { setActiveSelected(item); setInactiveSelected(null) }}
                className={cn(
                  'cursor-pointer px-3 py-2 text-sm transition-colors',
                  activeSelected === item
                    ? 'bg-green-50 font-medium text-green-700'
                    : 'text-gray-600 hover:bg-gray-100',
                )}
              >
                {labels[item]}
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  )
}
