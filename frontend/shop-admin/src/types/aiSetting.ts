export interface AiSetting {
  configured: boolean
  provider: string | null
  keyLast4: string | null
  model: string | null
  enabled: boolean
  updatedAt: string | null
}

export interface AiSettingInput {
  apiKey: string
  model: string
  enabled: boolean
}
