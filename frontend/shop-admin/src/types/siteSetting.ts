/** 사이트 공통 설정 항목. 비밀 항목은 preview 에 끝 4자리만 온다. */
export interface SiteSetting {
  key: string
  provider: string
  label: string
  usage: string
  secret: boolean
  testable: boolean
  set: boolean
  preview: string | null
  updatedAt: string | null
}

export interface SiteSettingTestResult {
  ok: boolean
  message: string
}
