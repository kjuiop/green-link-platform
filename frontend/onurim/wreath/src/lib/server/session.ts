import { createHmac, randomUUID, timingSafeEqual } from 'node:crypto'

// 비로그인 고객을 브라우저 단위로 구분하는 쿠키. shop-api 가 AI 호출 한도(사용자별 시간당 횟수)를 세는 데만 쓴다.
// 값은 무작위 uuid + 서명이라 개인정보가 없고, httpOnly 라 화면 스크립트가 읽지 못한다. 서버(프록시)에서만 쓴다.
export const SESSION_COOKIE = 'wf_sid'
export const SESSION_MAX_AGE = 60 * 60 * 24 * 30

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/

// 새 환경변수 없이 프록시 시크릿을 쓰되, 용도 문자열을 붙여 다른 서명과 섞이지 않게 한다.
function sign(id: string, secret: string): string {
  return createHmac('sha256', secret).update(`wreath-session:${id}`).digest('base64url')
}

export function newSessionId(): string {
  return randomUUID()
}

export function signSession(id: string, secret: string): string {
  return `${id}.${sign(id, secret)}`
}

/** 서명이 맞으면 uuid, 아니면 null(새로 발급). */
export function verifySession(value: string | undefined, secret: string): string | null {
  if (!value || !secret) return null
  const dot = value.indexOf('.')
  if (dot < 0) return null
  const id = value.slice(0, dot)
  if (!UUID.test(id)) return null
  const given = Buffer.from(value.slice(dot + 1))
  const expected = Buffer.from(sign(id, secret))
  return given.length === expected.length && timingSafeEqual(given, expected) ? id : null
}
