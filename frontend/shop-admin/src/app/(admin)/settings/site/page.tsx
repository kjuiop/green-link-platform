'use client'

import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Skeleton } from '@/components/ui/skeleton'
import { fetchSiteSettings, saveSiteSetting, testSiteSetting } from '@/lib/api/siteSettingApi'
import type { SiteSetting, SiteSettingTestResult } from '@/types/siteSetting'

function errorMessage(e: unknown, fallback: string): string {
  return e instanceof Error ? e.message : fallback
}

function dateTime(value: string): string {
  return value.replace('T', ' ').slice(0, 16)
}

/** 제공사별로 묶는다(목록 순서 유지). */
function groupByProvider(items: SiteSetting[]): [string, SiteSetting[]][] {
  const groups = new Map<string, SiteSetting[]>()
  for (const item of items) groups.set(item.provider, [...(groups.get(item.provider) ?? []), item])
  return [...groups.entries()]
}

export default function SiteSettingsPage() {
  const [items, setItems] = useState<SiteSetting[] | null>(null)
  const [loadError, setLoadError] = useState('')

  useEffect(() => {
    let cancelled = false
    fetchSiteSettings()
      .then((result) => { if (!cancelled) setItems(result) })
      .catch((e) => { if (!cancelled) setLoadError(errorMessage(e, '사이트 설정을 불러오지 못했습니다.')) })
    return () => { cancelled = true }
  }, [])

  function replace(updated: SiteSetting) {
    setItems((current) => current?.map((i) => (i.key === updated.key ? updated : i)) ?? current)
  }

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-bold">사이트 설정</h1>
        <p className="mt-1 text-sm text-gray-500">
          모든 회사·브랜드가 함께 쓰는 외부 서비스 키입니다. 저장하면 1분 안에 반영됩니다.
        </p>
      </div>

      {loadError ? (
        <p className="py-8 text-center text-sm text-red-500">{loadError}</p>
      ) : items === null ? (
        <Skeleton className="h-40 w-full" />
      ) : (
        groupByProvider(items).map(([provider, group]) => (
          <Card key={provider}>
            <CardHeader>
              <CardTitle>{provider}</CardTitle>
            </CardHeader>
            <CardContent className="space-y-6">
              {group.map((item) => (
                <SettingRow key={item.key} item={item} onChange={replace} />
              ))}
            </CardContent>
          </Card>
        ))
      )}
    </div>
  )
}

function SettingRow({ item, onChange }: { item: SiteSetting; onChange: (item: SiteSetting) => void }) {
  const [value, setValue] = useState('')
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')
  const [test, setTest] = useState<SiteSettingTestResult | null>(null)
  const inputId = `site-setting-${item.key}`

  function reset() {
    setMessage('')
    setError('')
    setTest(null)
  }

  async function save(e: React.FormEvent) {
    e.preventDefault()
    if (busy) return
    reset()
    if (!value.trim()) {
      setError('값을 입력하세요.')
      return
    }
    setBusy(true)
    try {
      onChange(await saveSiteSetting(item.key, value))
      setValue('')
      setMessage('저장했습니다.')
    } catch (err) {
      setError(errorMessage(err, '저장하지 못했습니다.'))
    } finally {
      setBusy(false)
    }
  }

  async function remove() {
    if (busy) return
    if (!window.confirm(`${item.provider} ${item.label}를 삭제합니다. 삭제하면 이 키를 쓰는 기능(${item.usage})이 멈춥니다. 계속할까요?`)) return
    reset()
    setBusy(true)
    try {
      onChange(await saveSiteSetting(item.key, ''))
      setValue('')
      setMessage('삭제했습니다.')
    } catch (err) {
      setError(errorMessage(err, '삭제하지 못했습니다.'))
    } finally {
      setBusy(false)
    }
  }

  async function check() {
    if (busy) return
    reset()
    setBusy(true)
    try {
      setTest(await testSiteSetting(item.key))
    } catch (err) {
      setError(errorMessage(err, '연결을 확인하지 못했습니다.'))
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={save} className="space-y-2">
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <label htmlFor={inputId} className="text-sm font-medium">{item.label}</label>
        <span className="text-xs text-gray-500">사용처: {item.usage}</span>
      </div>

      <div className="rounded-md bg-gray-50 px-3 py-2 text-sm">
        {item.set ? (
          <>
            <span className="font-medium text-green-700">설정됨</span>
            <span className="ml-2 break-all text-gray-600">{item.secret ? `····${item.preview ?? ''}` : item.preview}</span>
            {item.updatedAt && <span className="ml-2 text-gray-400">· {dateTime(item.updatedAt)} 수정</span>}
          </>
        ) : (
          <span className="text-gray-500">미설정 — 설정 전에는 이 키를 쓰는 기능이 꺼진 것처럼 동작합니다.</span>
        )}
      </div>

      <Input
        id={inputId}
        type={item.secret ? 'password' : 'text'}
        autoComplete="off"
        spellCheck={false}
        maxLength={500}
        placeholder={item.set ? '변경할 때만 새 값을 입력하세요' : '값을 입력하세요'}
        value={value}
        onChange={(e) => setValue(e.target.value)}
        disabled={busy}
      />
      {item.secret && <p className="text-xs text-gray-500">암호화해 보관하며 다시 조회할 수 없습니다.</p>}

      {error && <p role="alert" className="text-sm text-red-500">{error}</p>}
      {message && <p role="status" className="text-sm text-green-700">{message}</p>}
      {test && (
        test.ok ? (
          <p role="status" className="text-sm text-green-700">연결 확인: {test.message}</p>
        ) : (
          <p role="alert" className="rounded-md bg-amber-50 px-3 py-2 text-sm text-amber-700">연결 확인 실패: {test.message}</p>
        )
      )}

      <div className="flex flex-wrap gap-2">
        <Button type="submit" disabled={busy}>{busy ? '처리 중…' : '저장'}</Button>
        {item.set && item.testable && (
          <Button type="button" variant="outline" disabled={busy} onClick={check}>연결 확인</Button>
        )}
        {item.set && (
          <Button type="button" variant="destructive" disabled={busy} onClick={remove}>삭제</Button>
        )}
      </div>
    </form>
  )
}
