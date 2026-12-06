export interface AiVerification {
  ok: boolean
  code: string | null
  message: string | null
}

export interface AiSetting {
  configured: boolean
  provider: string | null
  keyLast4: string | null
  model: string | null
  enabled: boolean
  updatedAt: string | null
  verification: AiVerification | null
}

export interface AiSettingInput {
  apiKey: string
  model: string
  enabled: boolean
}
