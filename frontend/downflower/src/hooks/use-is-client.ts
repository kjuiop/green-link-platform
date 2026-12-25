import { useSyncExternalStore } from 'react'

const noopSubscribe = () => () => {}

/**
 * 서버·hydration 첫 렌더는 false, 브라우저 마운트 후 true (#1174).
 * 세션(localStorage) 값으로 그리는 화면이 빌드 때 그린 HTML 과 달라 hydration 오류(React #418)가 나지 않게 한다.
 */
export function useIsClient(): boolean {
  return useSyncExternalStore(noopSubscribe, () => true, () => false)
}
