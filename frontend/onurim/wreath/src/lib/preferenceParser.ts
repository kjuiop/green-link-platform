import type { Preference, PreferenceKey, ProductCategory, Region, RegionOption } from '@/types/wreath'

export interface PreferenceIntent {
  priorities: PreferenceKey[]
  budget?: number | null
  category?: ProductCategory | 'ALL'
  region?: Region
  reset?: boolean
  next?: boolean
  choose?: ChooseTarget
  unrecognized: boolean
}

export type ChooseTarget = 'TOP' | 'CHEAPER' | 'FASTER' | 'QUICKER'

const PRIORITY_RULES: { key: PreferenceKey; pattern: RegExp }[] = [
  { key: 'PRICE', pattern: /최저가|싸|저렴|가격|값/ },
  { key: 'ON_TIME', pattern: /정시|이행률|늦|지각|시간\s*맞|제시간/ },
  { key: 'ACCURACY', pattern: /품질|리본|정확|오기재|실수/ },
  { key: 'FAST_ACCEPT', pattern: /빠른\s*응답|응답|수락/ },
  { key: 'URGENT', pattern: /급해|긴급|당장|빨리/ },
]

const CATEGORY_RULES: { value: ProductCategory | 'ALL'; pattern: RegExp }[] = [
  { value: 'RICE_WREATH', pattern: /쌀\s*화환|쌀/ },
  { value: 'MEMORIAL', pattern: /근조/ },
  { value: 'ANNIVERSARY', pattern: /축하|결혼|개업/ },
  { value: 'FLOWER', pattern: /꽃다발|꽃바구니|꽃\s*(?:상품|종류|으로|말고)/ },
  { value: 'ALL', pattern: /전체\s*상품|다\s*보여|모든\s*상품/ },
]

const RESET_PATTERN = /처음부터|다시\s*시작|초기화/
const REGION_CHANGE_PATTERN = /바꿔|변경|말고|로\s*해/
const BUDGET_PATTERN = /(\d+(?:\.\d+)?)\s*만(?!\s*원?\s*(?:이상|부터|넘))\s*원?/
const NEXT_PATTERN = /다른\s*(?:곳|꽃집|데|업체)|또\s*없|다음\s*(?:곳|꽃집)|더\s*보여|딴\s*곳/
const CHOOSE_PATTERN = /할게|할래|이걸로|여기로|이\s*곳으로/
const CHOOSE_TARGETS: { target: Exclude<ChooseTarget, 'TOP'>; pattern: RegExp }[] = [
  { target: 'CHEAPER', pattern: /더\s*(?:저렴|싼|싸)/ },
  { target: 'FASTER', pattern: /더\s*빠른|더\s*빨리\s*수락/ },
  { target: 'QUICKER', pattern: /더\s*급|급한\s*곳/ },
]
const BUDGET_UP_PATTERN = /예산.*(올려|늘려|더)/

export function parsePreference(text: string, regions: RegionOption[]): PreferenceIntent {
  const input = text.trim()
  const intent: PreferenceIntent = { priorities: [], unrecognized: false }
  if (!input) return { ...intent, unrecognized: true }

  if (RESET_PATTERN.test(input)) {
    return { ...intent, reset: true }
  }

  const chooseVerb = CHOOSE_PATTERN.test(input)
  const chooseTarget = chooseVerb ? CHOOSE_TARGETS.find((t) => t.pattern.test(input))?.target : undefined
  if (chooseTarget) return { ...intent, choose: chooseTarget }

  const found: { key: PreferenceKey; index: number }[] = []
  for (const rule of PRIORITY_RULES) {
    const match = rule.pattern.exec(input)
    if (match) found.push({ key: rule.key, index: match.index })
  }
  intent.priorities = found.sort((a, b) => a.index - b.index).map((f) => f.key)

  const budget = BUDGET_PATTERN.exec(input)
  if (budget) intent.budget = Math.round(Number(budget[1]) * 10_000)
  else if (BUDGET_UP_PATTERN.test(input)) intent.budget = null

  for (const rule of CATEGORY_RULES) {
    if (rule.pattern.test(input)) {
      intent.category = rule.value
      break
    }
  }

  if (REGION_CHANGE_PATTERN.test(input)) {
    for (const option of regions) {
      const sigungu = option.sigunguList.find((name) => input.includes(name))
      if (sigungu) {
        intent.region = { sido: option.sido, sigungu }
        break
      }
    }
  }

  const hasCondition =
    intent.priorities.length > 0 ||
    intent.budget !== undefined ||
    intent.category !== undefined ||
    intent.region !== undefined
  if (!hasCondition) {
    if (chooseVerb) return { ...intent, choose: 'TOP' }
    if (NEXT_PATTERN.test(input)) return { ...intent, next: true }
  }

  intent.unrecognized = !hasCondition
  return intent
}

export function applyIntent(
  prev: Preference,
  intent: PreferenceIntent,
  defaultCategory: Preference['category'],
  lastTopId?: string,
): Preference {
  if (intent.reset) return { priorities: [], budget: null, category: defaultCategory }
  if (intent.next) {
    const excluded = prev.excluded ?? []
    return lastTopId && !excluded.includes(lastTopId) ? { ...prev, excluded: [...excluded, lastTopId] } : prev
  }
  const priorities = [...intent.priorities, ...prev.priorities.filter((p) => !intent.priorities.includes(p))]
  return {
    priorities,
    budget: intent.budget === undefined ? prev.budget : intent.budget,
    category: intent.category ?? prev.category,
  }
}
