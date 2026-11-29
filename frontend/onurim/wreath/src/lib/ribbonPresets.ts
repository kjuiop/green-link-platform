import type { EventKind } from '@/types/wreath'

export const RIBBON_PRESETS: Record<EventKind, string[]> = {
  FUNERAL: ['謹弔', '삼가 故人의 冥福을 빕니다', '깊은 애도를 표합니다'],
  WEDDING: ['祝 結婚', '祝 華婚', '결혼을 진심으로 축하합니다'],
  OTHER: ['祝 開業', '祝 昇進', '축하합니다'],
}
