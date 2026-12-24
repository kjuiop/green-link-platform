export const won = (n: number) => `${n.toLocaleString('ko-KR')}원`
export const signedWon = (n: number) => (n < 0 ? `−${won(-n)}` : won(n))
export const day = (iso: string) => iso.slice(0, 10).replaceAll('-', '.')

export function today(): string {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/** 숫자만 받은 금액 칸 → 정수(빈칸·잘못된 값은 0) */
export function amountOf(text: string): number {
  const n = Number(text.replaceAll(',', ''))
  return Number.isInteger(n) && n > 0 ? n : 0
}

export function errorMessage(e: unknown, fallback: string): string {
  return e instanceof Error ? e.message : fallback
}
