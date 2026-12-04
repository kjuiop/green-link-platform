import { useSyncExternalStore } from 'react'

/** 데모 예시(가짜 부고·청첩 문구)는 로컬·dev 도메인에서만 보인다. 서버 렌더에서는 숨긴다(운영 기본값). */
export function isDemoHost(hostname: string): boolean {
  return hostname === 'localhost' || hostname === '127.0.0.1' || hostname.startsWith('dev-') || hostname.startsWith('dev.')
}

const noop = () => () => {}

export function useDemoVisible(): boolean {
  return useSyncExternalStore(
    noop,
    () => isDemoHost(window.location.hostname),
    () => false,
  )
}
