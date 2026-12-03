'use client'

import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Skeleton } from '@/components/ui/skeleton'
import { deleteAiSetting, fetchAiSetting, saveAiSetting } from '@/lib/api/aiSettingApi'
import { fetchBrands } from '@/lib/api/brandApi'
import { useSession } from '@/lib/useSession'
import type { AiSetting } from '@/types/aiSetting'
import type { Brand } from '@/types/brand'

const SELECT_CLASS = 'h-8 rounded-md border border-gray-200 bg-white px-2 text-sm'

function errorMessage(e: unknown, fallback: string): string {
  return e instanceof Error ? e.message : fallback
}

function dateTime(value: string): string {
  return value.replace('T', ' ').slice(0, 16)
}

export default function ShopSettingsPage() {
  const { session } = useSession()

  const [brands, setBrands] = useState<Brand[] | null>(null)
  const [brandsError, setBrandsError] = useState(false)
  const [brandId, setBrandId] = useState<number | null>(null)

  const [setting, setSetting] = useState<AiSetting | null>(null)
  const [loadError, setLoadError] = useState('')
  const [reloadKey, setReloadKey] = useState(0)

  const [apiKey, setApiKey] = useState('')
  const [model, setModel] = useState('')
  const [enabled, setEnabled] = useState(true)
  const [saving, setSaving] = useState(false)
  const [message, setMessage] = useState('')
  const [formError, setFormError] = useState('')

  const companyId = brands?.find((b) => b.id === brandId)?.companyId ?? null

  useEffect(() => {
    if (!session) return
    let cancelled = false
    fetchBrands()
      .then((result) => {
        if (cancelled) return
        setBrands(result)
        setBrandId((current) => current ?? result[0]?.id ?? null)
      })
      .catch(() => { if (!cancelled) setBrandsError(true) })
    return () => { cancelled = true }
  }, [session])

  useEffect(() => {
    if (companyId === null) return
    let cancelled = false
    fetchAiSetting(companyId)
      .then((result) => {
        if (cancelled) return
        setSetting(result)
        setModel(result.model ?? '')
        setEnabled(result.configured ? result.enabled : true)
        setLoadError('')
      })
      .catch((e) => { if (!cancelled) setLoadError(errorMessage(e, 'AI 설정을 불러오지 못했습니다.')) })
    return () => { cancelled = true }
  }, [companyId, reloadKey])

  function changeBrand(next: string) {
    setBrandId(Number(next))
    setSetting(null)
    setLoadError('')
    setApiKey('')
    setModel('')
    setMessage('')
    setFormError('')
  }

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    if (companyId === null || saving) return
    setMessage('')
    setFormError('')
    if (!setting?.configured && !apiKey.trim()) {
      setFormError('API 키를 입력하세요.')
      return
    }
    setSaving(true)
    try {
      const saved = await saveAiSetting(companyId, { apiKey, model, enabled })
      setSetting(saved)
      setModel(saved.model ?? '')
      setEnabled(saved.enabled)
      setApiKey('')
      setMessage(apiKey.trim() ? 'API 키를 확인하고 저장했습니다.' : '설정을 저장했습니다.')
    } catch (err) {
      setApiKey('')
      setFormError(errorMessage(err, '저장하지 못했습니다.'))
    } finally {
      setSaving(false)
    }
  }

  async function remove() {
    if (companyId === null || saving) return
    if (!window.confirm('등록된 API 키를 삭제합니다. 삭제하면 고객 화면의 AI 읽기가 중단됩니다. 계속할까요?')) return
    setMessage('')
    setFormError('')
    setSaving(true)
    try {
      await deleteAiSetting(companyId)
      setApiKey('')
      setModel('')
      setEnabled(true)
      setSetting(null)
      setReloadKey((k) => k + 1)
      setMessage('API 키를 삭제했습니다.')
    } catch (err) {
      setFormError(errorMessage(err, '삭제하지 못했습니다.'))
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h1 className="text-xl font-bold">쇼핑몰 설정</h1>
        {brands && brands.length > 0 && (
          <select
            aria-label="브랜드 선택"
            className={SELECT_CLASS}
            value={brandId ?? ''}
            onChange={(e) => changeBrand(e.target.value)}
          >
            {brands.map((b) => (
              <option key={b.id} value={b.id}>{b.name}</option>
            ))}
          </select>
        )}
      </div>

      {brandsError ? (
        <p className="py-8 text-center text-sm text-red-500">브랜드 목록을 불러오지 못했습니다.</p>
      ) : brands === null ? (
        <Skeleton className="h-24 w-full" />
      ) : brands.length === 0 ? (
        <Card>
          <CardContent>
            <p className="py-8 text-center text-sm text-gray-400">
              브랜드가 없습니다. 브랜드 관리에서 브랜드를 먼저 만드세요.
            </p>
          </CardContent>
        </Card>
      ) : (
        <Card>
          <CardHeader>
            <CardTitle>AI 읽기 (Anthropic Claude)</CardTitle>
          </CardHeader>
          <CardContent className="space-y-4">
            <p className="text-sm text-gray-600">
              고객이 붙여넣은 부고·청첩 문자에서 장소·일시·고인(신랑신부) 정보를 읽어 주문서에 채웁니다.
              이 설정은 브랜드가 아니라 <b>회사 전체</b>에 적용되며, 호출 비용은 등록한 키의 Anthropic 계정에 청구됩니다.
            </p>

            {loadError ? (
              <p className="text-sm text-red-500">{loadError}</p>
            ) : setting === null ? (
              <Skeleton className="h-32 w-full" />
            ) : (
              <>
                <div className="rounded-md bg-gray-50 px-3 py-2 text-sm">
                  {setting.configured ? (
                    <>
                      <span className="font-medium text-green-700">등록됨</span>
                      <span className="ml-2 text-gray-600">키 끝자리 ····{setting.keyLast4}</span>
                      {setting.updatedAt && <span className="ml-2 text-gray-400">· {dateTime(setting.updatedAt)} 수정</span>}
                      {!setting.enabled && <span className="ml-2 font-medium text-amber-600">· 사용 중지</span>}
                    </>
                  ) : (
                    <span className="text-gray-500">등록된 API 키가 없습니다. 키를 등록하기 전에는 AI 읽기가 동작하지 않습니다.</span>
                  )}
                </div>

                <form onSubmit={submit} className="space-y-3">
                  <div className="space-y-1">
                    <label htmlFor="ai-key" className="text-sm font-medium">API 키</label>
                    <Input
                      id="ai-key"
                      type="password"
                      autoComplete="off"
                      spellCheck={false}
                      maxLength={300}
                      placeholder={setting.configured ? '변경할 때만 새 키를 입력하세요' : 'sk-ant-...'}
                      value={apiKey}
                      onChange={(e) => setApiKey(e.target.value)}
                      disabled={saving}
                    />
                    <p className="text-xs text-gray-500">저장하면 키를 실제로 확인한 뒤 암호화해 보관하며, 다시 조회할 수 없습니다.</p>
                  </div>

                  <div className="space-y-1">
                    <label htmlFor="ai-model" className="text-sm font-medium">모델 (선택)</label>
                    <Input
                      id="ai-model"
                      maxLength={100}
                      placeholder="비워 두면 기본 모델(Claude Haiku 4.5)을 사용합니다"
                      value={model}
                      onChange={(e) => setModel(e.target.value)}
                      disabled={saving}
                    />
                  </div>

                  <label className="flex items-center gap-2 text-sm">
                    <input
                      type="checkbox"
                      checked={enabled}
                      onChange={(e) => setEnabled(e.target.checked)}
                      disabled={saving}
                    />
                    AI 읽기 사용
                  </label>

                  {formError && <p role="alert" className="text-sm text-red-500">{formError}</p>}
                  {message && <p role="status" className="text-sm text-green-700">{message}</p>}

                  <div className="flex flex-wrap gap-2">
                    <Button type="submit" disabled={saving}>{saving ? '저장 중…' : '저장'}</Button>
                    {setting.configured && (
                      <Button type="button" variant="destructive" disabled={saving} onClick={remove}>키 삭제</Button>
                    )}
                  </div>
                </form>

                <p className="text-xs text-gray-500">
                  사용 한도 안내: Anthropic Console에서 이 키가 속한 워크스페이스의 월 사용 한도(Spend limit)를 설정해 두세요.
                  이 시스템은 IP당 시간당 20회, 회사당 시간당 300회로 호출을 제한합니다.
                </p>
              </>
            )}
          </CardContent>
        </Card>
      )}
    </div>
  )
}
