// 홈 입력창의 주문 문의 알아듣기. AI 를 부르지 않는 규칙만 쓴다(애매하면 기존 부고·청첩 읽기 결과 NOT_EVENT 뒤에 다시 본다).

export const ORDER_NO = /\bS-\d{8}-[A-Z0-9]{6}\b/i
const INQUIRY = /(주문\s*(한|했|내역|상태|조회|확인|번호)|배송|도착|언제\s*(와|오|도착|받)|어떻게\s*됐|어떻게\s*되|조회|사진\s*(왔|와|안)|받았|진행)/
const EVENT_WORDS = /(부고|별세|소천|발인|빈소|입관|장례|영면|결혼|예식|청첩|혼례|신랑|신부)/
const LINK = /https?:\/\//i
const MAX_LENGTH = 120

export function extractOrderNo(text: string): string | null {
  const m = text.match(ORDER_NO)
  return m ? m[0].toUpperCase() : null
}

/** 부고 읽기 전에 바로 주문 문의로 볼 문장: 짧고 링크 없고, 주문번호가 있거나 문의 말이 있고 행사 말이 없다 */
export function isClearOrderInquiry(text: string): boolean {
  const t = text.trim()
  if (!t || t.length > MAX_LENGTH || LINK.test(t)) return false
  if (ORDER_NO.test(t)) return true
  return INQUIRY.test(t) && !EVENT_WORDS.test(t)
}

/** 부고·청첩 읽기가 NOT_EVENT 로 끝났을 때 주문 문의로 넘길지 */
export function mayBeOrderInquiry(text: string): boolean {
  const t = text.trim()
  return t.length <= MAX_LENGTH && !LINK.test(t) && INQUIRY.test(t)
}

const HANDOFF_KEY = 'wreath.inquiry.v1'

/** 문의 문장을 /ask 로 넘긴다(URL 에 남기지 않음) */
export function handOffInquiry(text: string) {
  sessionStorage.setItem(HANDOFF_KEY, text.trim().slice(0, MAX_LENGTH))
}

export function takeInquiry(): string {
  const v = sessionStorage.getItem(HANDOFF_KEY) ?? ''
  sessionStorage.removeItem(HANDOFF_KEY)
  return v
}
