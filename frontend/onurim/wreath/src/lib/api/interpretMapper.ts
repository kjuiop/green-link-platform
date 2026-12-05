import type { ChooseTarget, PreferenceIntent } from '@/lib/preferenceParser'
import type { PreferenceKey, ProductCategory } from '@/types/wreath'

/** shop-api `POST /api/shop/brands/{slug}/ai/interpret` 응답. understood=false 면 화면이 되묻는다. */
export interface InterpretResponse {
  kind: 'SCHEDULE' | 'PREFERENCE'
  understood: boolean
  scheduledAt: string
  evidence: string
  priorities: string[]
  budget: number | null
  category: string | null
  next: boolean
  reset: boolean
  choose: string | null
}

const PREFERENCE_KEYS: PreferenceKey[] = ['PRICE', 'ON_TIME', 'ACCURACY', 'FAST_ACCEPT', 'URGENT']
const CATEGORIES: (ProductCategory | 'ALL')[] = ['MEMORIAL', 'ANNIVERSARY', 'RICE_WREATH', 'FLOWER', 'ALL']
const CHOOSE_TARGETS: ChooseTarget[] = ['TOP', 'CHEAPER', 'FASTER', 'QUICKER']

function oneOf<T extends string>(values: readonly T[], value: string | null | undefined): T | undefined {
  return values.find((v) => v === value)
}

/**
 * 선호 해석 응답 → 규칙 해석과 같은 형식. 서버가 검증하지만 화면 쪽에서도 정해진 값만 받는다.
 * budget: 응답의 null 은 "언급 없음"이라 undefined 로 둔다(PreferenceIntent 의 null 은 "예산 해제"라 기존 예산이 지워짐).
 * 지역 바꾸기(region)는 규칙으로만 처리한다.
 */
export function toPreferenceIntent(res: InterpretResponse): PreferenceIntent {
  const priorities = (res.priorities ?? [])
    .map((p) => oneOf(PREFERENCE_KEYS, p))
    .filter((p): p is PreferenceKey => p !== undefined)
  const intent: PreferenceIntent = {
    priorities: [...new Set(priorities)],
    budget: typeof res.budget === 'number' && res.budget > 0 ? res.budget : undefined,
    category: oneOf(CATEGORIES, res.category),
    next: res.next || undefined,
    reset: res.reset || undefined,
    choose: oneOf(CHOOSE_TARGETS, res.choose),
    unrecognized: false,
  }
  const understood =
    intent.priorities.length > 0 ||
    intent.budget !== undefined ||
    intent.category !== undefined ||
    !!intent.next ||
    !!intent.reset ||
    intent.choose !== undefined
  return { ...intent, unrecognized: !understood }
}
