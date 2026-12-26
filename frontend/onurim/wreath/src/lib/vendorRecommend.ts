import { PRODUCT_CATEGORIES } from '@/lib/categories'
import { eventKindLabel } from '@/lib/event'
import { formatPrice, formatScheduledAt } from '@/lib/format'
import type { ChooseTarget } from '@/lib/preferenceParser'
import type {
  AlternativePick,
  EventInfo,
  EventKind,
  Preference,
  PreferenceKey,
  Product,
  ProductCategory,
  Vendor,
  VendorChatMessage,
} from '@/types/wreath'

export type CategoryFilter = ProductCategory | 'ALL'

export const MIN_RATED_DELIVERIES = 30
export const URGENT_LEAD_HOURS = 2

const PRIORITY_LABEL: Record<PreferenceKey, string> = {
  PRICE: '가격',
  ON_TIME: '정시 배송',
  ACCURACY: '리본·상품 정확도',
  FAST_ACCEPT: '빠른 수락',
  URGENT: '긴급 준비',
}

const CHOOSE_CHIP = '이걸로 할게요'
const NEXT_CHIP = '다른 곳도 보여줘'

const SUGGESTIONS: { key: PreferenceKey; text: string }[] = [
  { key: 'PRICE', text: '가장 저렴한 곳으로 골라줘' },
  { key: 'ON_TIME', text: '배송 이행률이 높은 곳으로 골라줘' },
  { key: 'ACCURACY', text: '품질 좋은 곳으로 골라줘' },
  { key: 'FAST_ACCEPT', text: '응답이 빠른 곳으로 골라줘' },
  { key: 'URGENT', text: '급해요, 빨리 준비되는 곳으로' },
]

export const GUIDE_TEXT =
  '아직 그 말은 고르는 기준으로 바꾸기 어려워요. 가격, 정시 배송, 품질(리본·상품 정확도), 응답 속도, 긴급 준비로 골라드릴 수 있어요. 예산(예: 10만원 이내), 상품 종류(예: 쌀화환), 지역 변경(예: 송파구로 바꿔줘)도 말씀해 주세요. 추천을 받은 뒤에는 "이걸로 할게요", "다른 곳도 보여줘"라고 말씀하셔도 돼요.'
export const NO_MORE_TEXT = '이 조건에서는 더 보여드릴 곳이 없어요. 예산이나 상품 종류를 바꿔 보시겠어요?'
export const NO_RECOMMENDATION_TEXT = '먼저 추천을 받아 보세요. 조건을 말씀해 주시면 꽃집을 골라드릴게요.'
export const NO_ALTERNATIVE_TEXT = '그 선택지는 이번 추천에 없어요. 위에 보이는 꽃집 중에서 골라 주세요.'

/** 배송 기록(성적)으로 고르는 기준. 기록이 하나도 없으면 이 기준들은 쓸 수 없다. */
const STAT_KEYS: PreferenceKey[] = ['ON_TIME', 'ACCURACY', 'FAST_ACCEPT', 'URGENT']

export function hasVendorStats(vendor: Vendor): boolean {
  const { onTimeRate, avgAcceptMinutes, accuracyRate, minLeadHours } = vendor.stats
  return onTimeRate !== null || avgAcceptMinutes !== null || accuracyRate !== null || minLeadHours !== null
}

/** 후보 중 배송 기록이 있는 꽃집이 하나라도 있나. 없으면(지금 실제 데이터) 가격·종류·예산으로만 고른다. */
export function anyStats(vendors: Vendor[]): boolean {
  return vendors.some(hasVendorStats)
}

export function isRated(vendor: Vendor): boolean {
  return vendor.stats.totalDeliveries >= MIN_RATED_DELIVERIES
}

export function priceOf(vendor: Vendor, category: CategoryFilter): number {
  const prices = vendor.products.filter((p) => category === 'ALL' || p.category === category).map((p) => p.price)
  return prices.length === 0 ? Infinity : Math.min(...prices)
}

export function hasProducts(vendor: Vendor, category: CategoryFilter): boolean {
  return priceOf(vendor, category) !== Infinity
}

export function isTightSchedule(scheduledAt: string, minLeadHours: number | null, now: number): boolean {
  if (!scheduledAt || minLeadHours === null) return false
  const time = new Date(scheduledAt).getTime()
  if (Number.isNaN(time)) return false
  return (time - now) / 3_600_000 < minLeadHours
}

function hasBatchim(word: string): boolean {
  const code = word.trim().charCodeAt(word.trim().length - 1)
  if (code < 0xac00 || code > 0xd7a3) return false
  return (code - 0xac00) % 28 !== 0
}

function isRieul(word: string): boolean {
  const code = word.trim().charCodeAt(word.trim().length - 1)
  return code >= 0xac00 && code <= 0xd7a3 && (code - 0xac00) % 28 === 8
}

export function copula(name: string): string {
  return hasBatchim(name) ? '이에요' : '예요'
}

export function topic(name: string): string {
  return hasBatchim(name) ? '은' : '는'
}

export function euro(name: string): string {
  return hasBatchim(name) && !isRieul(name) ? '으로' : '로'
}

function manwon(value: number): string {
  return `${Math.round(value / 1000) / 10}만원`
}

function compareNullLast(a: number | null, b: number | null, direction: 1 | -1): number {
  if (a === null && b === null) return 0
  if (a === null) return 1
  if (b === null) return -1
  return (a - b) * direction
}

function comparePrice(a: Vendor, b: Vendor, category: CategoryFilter): number {
  const pa = priceOf(a, category)
  const pb = priceOf(b, category)
  if (pa === pb) return 0
  return pa < pb ? -1 : 1
}

function compareBy(key: PreferenceKey, a: Vendor, b: Vendor, category: CategoryFilter): number {
  switch (key) {
    case 'PRICE':
      return comparePrice(a, b, category)
    case 'ON_TIME':
      return compareNullLast(a.stats.onTimeRate, b.stats.onTimeRate, -1)
    case 'ACCURACY':
      return compareNullLast(a.stats.accuracyRate, b.stats.accuracyRate, -1)
    case 'FAST_ACCEPT':
      return compareNullLast(a.stats.avgAcceptMinutes, b.stats.avgAcceptMinutes, 1)
    case 'URGENT':
      return compareNullLast(a.stats.minLeadHours, b.stats.minLeadHours, 1)
  }
}

const DEFAULT_ORDER: PreferenceKey[] = ['ON_TIME', 'FAST_ACCEPT', 'PRICE']

function rank(vendors: Vendor[], priorities: PreferenceKey[], category: CategoryFilter): Vendor[] {
  const order = [...priorities, ...DEFAULT_ORDER.filter((k) => !priorities.includes(k))]
  return [...vendors].sort((a, b) => {
    for (const key of order) {
      const diff = compareBy(key, a, b, category)
      if (diff !== 0) return diff
    }
    return a.name.localeCompare(b.name, 'ko')
  })
}

/** 배송 기록이 없으면(withStats=false) 기록 기준을 빼고, 남는 게 없으면 가격. */
export function effectivePriorities(preference: Preference, withStats = true): PreferenceKey[] {
  const asked = withStats ? preference.priorities : preference.priorities.filter((k) => !STAT_KEYS.includes(k))
  if (asked.length > 0) return asked
  return withStats ? ['ON_TIME'] : ['PRICE']
}

export interface AlternativeVendor extends AlternativePick {
  vendor: Vendor
}

export interface Recommendation {
  top: Vendor | null
  alternatives: AlternativeVendor[]
  lines: string[]
  notes: string[]
  summary: string
}

function contextLine(kind: EventKind, key: PreferenceKey, rated: boolean): string {
  switch (key) {
    case 'ON_TIME':
      return kind === 'FUNERAL'
        ? '근조는 시간이 가장 중요해서 정시 배송을 먼저 봤어요.'
        : '행사 시각에 맞춰 도착하는 게 중요해서 정시 배송을 먼저 봤어요.'
    case 'PRICE':
      return rated ? '가격을 가장 먼저 보고 골랐어요. 평가 기록이 있는 꽃집 안에서만 골랐어요.' : '가격을 가장 먼저 보고 골랐어요.'
    case 'ACCURACY':
      return '리본 문구나 상품이 틀리면 안 되니 정확도를 먼저 봤어요.'
    case 'FAST_ACCEPT':
      return '주문을 빨리 받아줘야 안심이라 수락 속도를 먼저 봤어요.'
    case 'URGENT':
      return '가장 빨리 준비할 수 있는 곳을 먼저 봤어요.'
  }
}

function metricText(vendor: Vendor, key: PreferenceKey, category: CategoryFilter): string | null {
  const { onTimeRate, accuracyRate, avgAcceptMinutes, minLeadHours } = vendor.stats
  switch (key) {
    case 'ON_TIME':
      return onTimeRate === null ? null : `정시 배송 ${onTimeRate}%`
    case 'ACCURACY':
      return accuracyRate === null ? null : `리본·상품 정확도 ${accuracyRate}%`
    case 'FAST_ACCEPT':
      return avgAcceptMinutes === null ? null : `평균 ${avgAcceptMinutes}분 내 수락`
    case 'URGENT':
      return minLeadHours === null ? null : `최소 ${minLeadHours}시간 전 주문 가능`
    case 'PRICE':
      return `${formatPrice(priceOf(vendor, category))}부터`
  }
}

function priceLine(top: Vendor, pool: Vendor[], preference: Preference, overBudget: boolean): string | null {
  const price = priceOf(top, preference.category)
  if (preference.budget !== null) {
    return overBudget
      ? `예산보다 ${formatPrice(price - preference.budget)} 높지만 이 조건에서 가장 가까워요.`
      : `예산 ${manwon(preference.budget)} 안이에요.`
  }
  const prices = pool.map((v) => priceOf(v, preference.category))
  if (prices.length < 2) return null
  const diff = price - prices.reduce((sum, p) => sum + p, 0) / prices.length
  if (diff >= 5000) return `지역 평균보다 약 ${manwon(diff)} 비싸요.`
  if (diff <= -5000) return `지역 평균보다 약 ${manwon(-diff)} 저렴해요.`
  return null
}

function alternativeLine(vendor: Vendor, category: CategoryFilter, lead: string, withStats: boolean): string {
  const price = `${formatPrice(priceOf(vendor, category))}부터`
  return isRated(vendor) || !withStats ? `${vendor.name} ${price} — ${lead}` : `${vendor.name} ${price} — ${lead}, 신규라 평가 부족해서 이행률은 확인하지 못했어요`
}

function fasterLead(vendor: Vendor, topPrice: number, category: CategoryFilter): string {
  const diff = priceOf(vendor, category) - topPrice
  const base = `평균 ${vendor.stats.avgAcceptMinutes}분 내 수락해요`
  return diff > 0 ? `${base}, ${manwon(diff)} 더 비싸요` : base
}

function findAlternatives(
  top: Vendor,
  pool: Vendor[],
  preference: Preference,
  tight: boolean,
  withStats: boolean,
): AlternativeVendor[] {
  const category = preference.category
  const others = pool.filter((v) => v.id !== top.id)
  const topPrice = priceOf(top, category)
  const picks: AlternativeVendor[] = []
  const used = new Set<string>()

  const add = (vendor: Vendor | undefined, tag: string, line: string) => {
    if (!vendor || used.has(vendor.id)) return
    used.add(vendor.id)
    picks.push({ vendorId: vendor.id, vendor, tag, line })
  }

  const cheaper = rank(
    others.filter((v) => priceOf(v, category) < topPrice),
    ['PRICE'],
    category,
  )[0]
  const faster = others
    .filter((v) => v.stats.avgAcceptMinutes !== null)
    .filter((v) => top.stats.avgAcceptMinutes === null || v.stats.avgAcceptMinutes! < top.stats.avgAcceptMinutes)
    .sort((a, b) => a.stats.avgAcceptMinutes! - b.stats.avgAcceptMinutes!)[0]
  const topLead = top.stats.minLeadHours
  const quicker = others
    .filter((v) => v.stats.minLeadHours !== null && (topLead === null || v.stats.minLeadHours < topLead))
    .sort((a, b) => a.stats.minLeadHours! - b.stats.minLeadHours!)[0]

  const makeCheaper = () =>
    add(
      cheaper,
      '더 저렴하게',
      cheaper ? alternativeLine(cheaper, category, `${manwon(topPrice - priceOf(cheaper, category))} 저렴해요`, withStats) : '',
    )
  const makeFaster = () =>
    add(faster, '더 빨리 수락', faster ? alternativeLine(faster, category, fasterLead(faster, topPrice, category), withStats) : '')
  const makeQuicker = () =>
    add(quicker, '더 급하게', quicker ? alternativeLine(quicker, category, `최소 ${quicker.stats.minLeadHours}시간 전 주문이면 돼요`, withStats) : '')

  if (tight) makeQuicker()
  makeCheaper()
  makeFaster()
  if (!tight) makeQuicker()
  return picks.slice(0, 2)
}

export function recommend(args: { vendors: Vendor[]; preference: Preference; event: EventInfo; now: number }): Recommendation {
  const { preference, event, now } = args
  const vendors = args.vendors.filter((v) => !preference.excluded?.includes(v.id))
  const category = preference.category
  const withStats = anyStats(vendors)
  const priorities = effectivePriorities(preference, withStats)
  const missing = withStats ? [] : preference.priorities.filter((k) => STAT_KEYS.includes(k))

  const inCategory = vendors.filter((v) => hasProducts(v, category))
  const withinBudget =
    preference.budget === null ? inCategory : inCategory.filter((v) => priceOf(v, category) <= preference.budget!)
  const overBudget = preference.budget !== null && withinBudget.length === 0
  const pool = overBudget ? inCategory : withinBudget

  const summaryParts = [
    ...(preference.budget !== null ? [`예산 ${manwon(preference.budget)} 이내`] : []),
    ...priorities.slice(0, 2).map((k) => `${PRIORITY_LABEL[k]} 우선`),
  ]
  const summary = `${summaryParts.join(', ')} 기준으로 다시 골랐어요.`

  if (pool.length === 0) {
    return { top: null, alternatives: [], lines: [], notes: [], summary }
  }

  const ranked = overBudget ? rank(pool, ['PRICE'], category) : rank(pool, priorities, category)
  const top = (withStats ? ranked.find(isRated) : undefined) ?? ranked[0]
  const tight = isTightSchedule(event.scheduledAt, top.stats.minLeadHours, now)

  const metrics = priorities
    .slice(0, 2)
    .map((k) => metricText(top, k, category))
    .filter((m): m is string => m !== null)
  if (isRated(top)) metrics.push(`${top.stats.totalDeliveries.toLocaleString('ko-KR')}건 배송 이력`)

  const lines = [
    missing.length > 0
      ? `아직 꽃집별 배송 기록이 없어 ${missing.map((k) => PRIORITY_LABEL[k]).join('·')}${euro(PRIORITY_LABEL[missing[missing.length - 1]])}는 고를 수 없어요. 가격 기준으로 골랐어요.`
      : contextLine(event.kind, priorities[0], isRated(top)),
  ]
  if (metrics.length > 0) lines.push(metrics.join(' · '))
  const price = priceLine(top, pool, preference, overBudget)
  if (price) lines.push(price)

  const notes: string[] = []
  if (tight) {
    notes.push(`행사까지 시간이 빠듯해요. ${top.name}${topic(top.name)} 최소 ${top.stats.minLeadHours}시간 전 주문이 필요하니 전화로 확인해 주세요.`)
  }
  if (withStats && !isRated(top)) {
    notes.push(`${top.name}${topic(top.name)} 아직 평가 데이터가 부족해서 정시 이행률을 판단하기 어려워요. 이 조건에서는 평가가 있는 꽃집이 없었어요.`)
  }

  return { top, alternatives: findAlternatives(top, pool, preference, tight, withStats), lines, notes, summary }
}

const KIND_PHRASE: Record<EventKind, string> = {
  FUNERAL: '근조',
  WEDDING: '결혼 축하',
  OTHER: '축하',
}

export function recapLine(event: EventInfo): string {
  const head = `${event.sigungu} ${KIND_PHRASE[event.kind] ?? eventKindLabel(event.kind)} 화환이시네요.`
  const when = event.scheduledAt ? formatScheduledAt(event.scheduledAt) : ''
  const where = event.venueName.trim()
  if (!when && !where) return head
  return `${head} ${[when, where].filter(Boolean).join(' ')} 건으로 이해했어요.`
}

const ALTERNATIVE_TAG: Record<Exclude<ChooseTarget, 'TOP'>, string> = {
  CHEAPER: '더 저렴하게',
  FASTER: '더 빨리 수락',
  QUICKER: '더 급하게',
}

export function findChosenVendor(
  message: VendorChatMessage,
  target: ChooseTarget,
  vendors: Vendor[],
): Vendor | undefined {
  const vendorId =
    target === 'TOP' ? message.topId : message.alternatives?.find((a) => a.tag === ALTERNATIVE_TAG[target])?.vendorId
  return vendors.find((v) => v.id === vendorId)
}

export function pickCheapestProduct(vendor: Vendor, category: CategoryFilter): Product | undefined {
  return vendor.products
    .filter((p) => category === 'ALL' || p.category === category)
    .reduce<Product | undefined>((best, p) => (!best || p.price < best.price ? p : best), undefined)
}

/** withStats=false 면 배송 기록 기준(정시·품질·응답·긴급) 칩은 뺀다. */
export function suggestionChips(preference: Preference, hasRecommendation: boolean, withStats = true): string[] {
  const chips = hasRecommendation ? [CHOOSE_CHIP, NEXT_CHIP] : []
  chips.push(
    ...SUGGESTIONS.filter((s) => !preference.priorities.includes(s.key))
      .filter((s) => withStats || !STAT_KEYS.includes(s.key))
      .map((s) => s.text),
  )
  if (preference.budget !== null) chips.push('예산을 올려서 보여줘')
  if (preference.priorities.length > 0 || preference.budget !== null || preference.excluded?.length) {
    chips.push('처음부터 다시 골라줘')
  }
  return chips
}

export function conditionSummary(preference: Preference, withStats = true): string {
  const parts = [
    ...effectivePriorities(preference, withStats)
      .slice(0, 2)
      .map((k) => PRIORITY_LABEL[k]),
  ]
  const priority = parts.length > 0 ? `우선: ${parts.join(' · ')}` : ''
  const budget = preference.budget !== null ? `예산 ${manwon(preference.budget)} 이내` : ''
  return [priority, budget].filter(Boolean).join(' | ')
}

const CATEGORY_NOUN: Record<ProductCategory, string> = {
  MEMORIAL: '근조화환',
  ANNIVERSARY: '축하화환',
  RICE_WREATH: '쌀화환',
  FLOWER: '꽃 상품',
}

/**
 * 추천할 곳이 없을 때 첫 문장. "골라봤어요" 같은 앞말 없이 왜 없는지와 대안부터 말한다.
 * 지역 꽃집은 있는데 이 종류 상품이 없으면, 같은 지역에서 받는 다른 종류와 꽃집 수를 알려 준다.
 */
export function emptyText(vendors: Vendor[], preference: Preference, sigungu: string): string {
  const category = preference.category
  if (category === 'ALL' || vendors.some((v) => hasProducts(v, category))) return notFoundText(preference)
  const others = PRODUCT_CATEGORIES.filter((c) => c.value !== category)
    .map((c) => ({ noun: CATEGORY_NOUN[c.value], count: vendors.filter((v) => hasProducts(v, c.value)).length }))
    .filter((c) => c.count > 0)
  const where = sigungu ? `${sigungu}에는` : '이 지역에는'
  const lead = `${where} 아직 ${CATEGORY_NOUN[category]}을 받는 꽃집이 없어요.`
  const alt = others.length > 0 ? ` ${others.map((c) => `${c.noun}은 ${c.count}곳`).join(', ')}에서 받아요.` : ''
  return `${lead}${alt} 다른 지역으로 바꿔 말씀해 주세요.`
}

export function notFoundText(preference: Preference): string {
  return preference.budget !== null
    ? '이 조건에 맞는 꽃집을 찾지 못했어요. 예산이나 상품 종류를 바꿔서 말씀해 주세요.'
    : '이 조건에 맞는 상품이 있는 꽃집을 찾지 못했어요. 상품 종류를 바꿔서 말씀해 주세요.'
}
