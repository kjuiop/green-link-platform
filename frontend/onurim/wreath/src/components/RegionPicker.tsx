'use client'

import { getRegionOptions } from '@/lib/api/wreathApi'
import { inputClass } from './Field'

interface RegionPickerProps {
  sido: string
  sigungu: string
  onChange: (sido: string, sigungu: string) => void
}

export function RegionPicker({ sido, sigungu, onChange }: RegionPickerProps) {
  const options = getRegionOptions()
  const sigunguList = options.find((o) => o.sido === sido)?.sigunguList ?? []

  return (
    <div className="grid grid-cols-2 gap-2">
      <select
        aria-label="시도"
        value={sido}
        onChange={(e) => onChange(e.target.value, '')}
        className={inputClass}
      >
        <option value="">시/도</option>
        {options.map((o) => (
          <option key={o.sido} value={o.sido}>
            {o.sido}
          </option>
        ))}
      </select>
      <select
        aria-label="시군구"
        value={sigungu}
        disabled={!sido}
        onChange={(e) => onChange(sido, e.target.value)}
        className={inputClass}
      >
        <option value="">시/군/구</option>
        {sigunguList.map((name) => (
          <option key={name} value={name}>
            {name}
          </option>
        ))}
      </select>
    </div>
  )
}
