/** 연락처 입력 자동 하이픈. 02 지역번호는 02-000-0000 / 02-0000-0000, 나머지는 000-000-0000 / 000-0000-0000 */
export function formatPhoneInput(value: string): string {
  const d = value.replace(/\D/g, '').slice(0, 11)
  if (d.startsWith('02')) {
    if (d.length <= 2) return d
    if (d.length <= 5) return `${d.slice(0, 2)}-${d.slice(2)}`
    if (d.length <= 9) return `${d.slice(0, 2)}-${d.slice(2, 5)}-${d.slice(5)}`
    return `${d.slice(0, 2)}-${d.slice(2, 6)}-${d.slice(6, 10)}`
  }
  if (d.length <= 3) return d
  if (d.length <= 6) return `${d.slice(0, 3)}-${d.slice(3)}`
  if (d.length <= 10) return `${d.slice(0, 3)}-${d.slice(3, 6)}-${d.slice(6)}`
  return `${d.slice(0, 3)}-${d.slice(3, 7)}-${d.slice(7)}`
}

/** 저장된 숫자만 연락처를 보기 좋게. 1588-1234 같은 대표번호(8자리)·02 지역번호·휴대폰 모두 */
export function formatPhone(value: string | null | undefined): string {
  if (!value) return ''
  const d = value.replace(/\D/g, '')
  if (d.length === 8 && /^1[5-9]/.test(d)) return `${d.slice(0, 4)}-${d.slice(4)}`
  if (d.length < 9) return value
  return formatPhoneInput(d)
}
