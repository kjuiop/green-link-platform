'use client'

import { useRegions } from '@/lib/useRegions'
import { inputClass } from './Field'

interface RegionPickerProps {
  sido: string
  sigungu: string
  onChange: (sido: string, sigungu: string) => void
}

export function RegionPicker({ sido, sigungu, onChange }: RegionPickerProps) {
  const { options, loading, failed } = useRegions()
  const sigunguList = options.find((o) => o.sido === sido)?.sigunguList ?? []

  if (!loading && (failed || options.length === 0)) {
    return (
      <p role="alert" className="rounded-xl bg-gray-50 px-3 py-2.5 text-sm text-gray-600">
        {failed ? '지역 목록을 불러오지 못했어요. 잠시 후 다시 시도해 주세요.' : '지금은 주문을 받는 지역이 없어요.'}
      </p>
    )
  }

  return (
    <div className="grid grid-cols-2 gap-2">
      <select
        aria-label="시도"
        value={sido}
        disabled={loading}
        onChange={(e) => onChange(e.target.value, '')}
        className={inputClass}
      >
        <option value="">{loading ? '불러오는 중…' : '시/도'}</option>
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
