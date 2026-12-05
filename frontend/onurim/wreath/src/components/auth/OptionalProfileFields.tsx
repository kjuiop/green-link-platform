'use client'

import { Chips, Field, inputClass } from '@/components/Field'
import type { Gender, Member } from '@/types/wreath'

const GENDERS: { value: Gender | ''; label: string }[] = [
  { value: '', label: '선택 안 함' },
  { value: 'FEMALE', label: '여성' },
  { value: 'MALE', label: '남성' },
]
const AGE_RANGES = ['10대', '20대', '30대', '40대', '50대', '60대', '70대 이상']
const MONTHS = Array.from({ length: 12 }, (_, i) => String(i + 1).padStart(2, '0'))
// 윤년 생일(2월 29일)도 고를 수 있게 2월은 29일까지
const DAYS_IN_MONTH = [31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31]

function daysOf(month: string): string[] {
  const count = month ? DAYS_IN_MONTH[Number(month) - 1] : 31
  return Array.from({ length: count }, (_, i) => String(i + 1).padStart(2, '0'))
}
const THIS_YEAR = new Date().getFullYear()
const YEARS = Array.from({ length: 90 }, (_, i) => String(THIS_YEAR - 14 - i))

export type OptionalProfile = { gender: Gender | ''; ageRange: string; birthMonth: string; birthDay: string; birthyear: string }
export const EMPTY_OPTIONAL_PROFILE: OptionalProfile = { gender: '', ageRange: '', birthMonth: '', birthDay: '', birthyear: '' }

/** 서버로 보낼 값(비운 항목은 undefined) */
export function toProfilePayload(p: OptionalProfile) {
  return {
    gender: p.gender || undefined,
    ageRange: p.ageRange || undefined,
    birthday: p.birthMonth && p.birthDay ? `${p.birthMonth}${p.birthDay}` : undefined,
    birthyear: p.birthyear || undefined,
  }
}

export function profileOfMember(member: Member): OptionalProfile {
  return {
    gender: member.gender ?? '',
    ageRange: member.ageRange ?? '',
    birthMonth: member.birthday?.slice(0, 2) ?? '',
    birthDay: member.birthday?.slice(2, 4) ?? '',
    birthyear: member.birthyear ?? '',
  }
}

/** 선택 정보 입력(성별·연령대·생일·출생연도). 가입·내 정보 화면이 함께 쓴다. */
export function OptionalProfileFields({
  value,
  onChange,
  disabled,
}: {
  value: OptionalProfile
  onChange: (next: OptionalProfile) => void
  disabled: boolean
}) {
  function update(patch: Partial<OptionalProfile>) {
    const next = { ...value, ...patch }
    // 월을 바꿔 일이 그 달에 없으면(4월 31일 등) 일을 비운다
    if (next.birthDay && !daysOf(next.birthMonth).includes(next.birthDay)) next.birthDay = ''
    onChange(next)
  }

  return (
    <fieldset disabled={disabled} className={`space-y-4 ${disabled ? 'opacity-50' : ''}`}>
      <Field label="성별">
        <Chips label="성별" options={GENDERS} value={value.gender} onChange={(gender) => update({ gender })} />
      </Field>
      <Field label="연령대">
        <select
          value={value.ageRange}
          onChange={(e) => update({ ageRange: e.target.value })}
          className={inputClass}
        >
          <option value="">선택 안 함</option>
          {AGE_RANGES.map((range) => (
            <option key={range} value={range}>
              {range}
            </option>
          ))}
        </select>
      </Field>
      <Field label="생일">
        <div className="flex gap-2">
          <select
            aria-label="생일 월"
            value={value.birthMonth}
            onChange={(e) => update({ birthMonth: e.target.value })}
            className={inputClass}
          >
            <option value="">월</option>
            {MONTHS.map((month) => (
              <option key={month} value={month}>
                {Number(month)}월
              </option>
            ))}
          </select>
          <select
            aria-label="생일 일"
            value={value.birthDay}
            onChange={(e) => update({ birthDay: e.target.value })}
            className={inputClass}
          >
            <option value="">일</option>
            {daysOf(value.birthMonth).map((day) => (
              <option key={day} value={day}>
                {Number(day)}일
              </option>
            ))}
          </select>
        </div>
      </Field>
      <Field label="출생연도">
        <select
          value={value.birthyear}
          onChange={(e) => update({ birthyear: e.target.value })}
          className={inputClass}
        >
          <option value="">선택 안 함</option>
          {YEARS.map((year) => (
            <option key={year} value={year}>
              {year}년
            </option>
          ))}
        </select>
      </Field>
    </fieldset>
  )
}
