export interface ConversationSummary {
  conversationId: string
  startedAt: string
  lastAt: string
  lineCount: number
  /** 이 대화에서 접수한 주문(없으면 null) */
  orderNo: string | null
  /** 읽기 실패·AI 오류 줄 수 */
  problemCount: number
  /** 고객이 처음 보낸 문장(앞부분) */
  preview: string | null
}

export interface ConversationPage {
  items: ConversationSummary[]
  total: number
  page: number
  size: number
}

export interface ConversationLine {
  id: number
  /** HOME 붙여넣기·읽기, EVENT 행사 확인, VENDOR 꽃집 추천, ORDER 주문서 */
  stage: string
  /** CUSTOMER 고객, AI, SYSTEM 서버 기록 */
  role: string
  /** MESSAGE, READ_EVENT, INTERPRET, NOTICE_ACK, ORDER */
  kind: string
  content: string
  /** 읽기·해석 응답 JSON 또는 실패 코드 */
  detail: string | null
  orderNo: string | null
  createdAt: string
}

export interface Conversation {
  conversationId: string
  lines: ConversationLine[]
}

export const STAGE_LABEL: Record<string, string> = {
  HOME: '읽기',
  EVENT: '행사 확인',
  VENDOR: '꽃집 추천',
  ORDER: '주문서',
}

export const KIND_LABEL: Record<string, string> = {
  READ_EVENT: '부고·청첩 읽기',
  INTERPRET: '답변 해석',
  NOTICE_ACK: '개인정보 안내 확인',
  ORDER: '주문 접수',
}

/** 읽기·해석 줄이 실패였는가(서버 문제 판정과 같은 기준) */
export function isProblemLine(line: ConversationLine): boolean {
  if (line.kind !== 'READ_EVENT' && line.kind !== 'INTERPRET') return false
  const d = line.detail ?? ''
  return d.includes('"status":"FAILED"') || d.includes('"error"')
}
