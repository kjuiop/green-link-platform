import type { NextRequest } from 'next/server'

// 서버 라우트(프록시·카카오 로그인)가 shop-api 를 부를 때 쓰는 주소와 사용자 IP 전달 헤더
export const BACKEND_URL = process.env.API_URL ?? 'http://localhost:8082'

/** 실제 사용자 IP 를 공유 시크릿과 함께 전달한다(shop-api 레이트 리밋이 Vercel IP 하나로 묶이지 않게). */
export function clientIpHeaders(request: NextRequest): Record<string, string> {
  const secret = process.env.SHOP_PROXY_SECRET ?? ''
  const clientIp = request.headers.get('x-forwarded-for')?.split(',')[0]?.trim() || request.headers.get('x-real-ip') || ''
  return clientIp ? { 'X-Shop-Client-Ip': clientIp, 'X-Shop-Proxy-Secret': secret } : {}
}
