'use client'

import { useCallback, useEffect, useState } from 'react'
import { ArrowDown, ArrowUp } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Skeleton } from '@/components/ui/skeleton'
import {
  createAdminMenu,
  deleteAdminMenu,
  fetchAdminMenus,
  reorderAdminMenus,
  updateAdminMenu,
} from '@/lib/api/menuApi'
import { ICON_KEYS, MENUS_CHANGED_EVENT, MenuIcon } from '@/lib/menuIcons'
import { cn } from '@/lib/utils'
import type { ShopRole } from '@/types/auth'
import type { AdminMenu } from '@/types/menu'

const ROLES: { value: ShopRole; label: string }[] = [
  { value: 'SUPER_ADMIN', label: '슈퍼관리자' },
  { value: 'PARTNER_ADMIN', label: '파트너 관리자' },
  { value: 'BRAND_ADMIN', label: '브랜드 관리자' },
]
const ROLE_LABEL = Object.fromEntries(ROLES.map((r) => [r.value, r.label])) as Record<ShopRole, string>

const SELECT_CLASS = 'h-9 rounded-md border border-gray-200 bg-white px-2 text-sm'

type Kind = 'item' | 'group'
interface Form {
  editingId: number | null
  kind: Kind
  name: string
  url: string
  icon: string
  parentId: string
  originalParentId: number | null
  roles: ShopRole[]
  protectedMenu: boolean
}

const EMPTY_FORM: Form = {
  editingId: null, kind: 'item', name: '', url: '', icon: '', parentId: '', originalParentId: null, roles: [], protectedMenu: false,
}

function validate(f: Form): string {
  if (!f.name.trim() || f.name.length > 100) return '이름을 입력하세요 (100자 이내).'
  if (f.kind === 'item') {
    if (!f.url.startsWith('/') || f.url.length > 200) return "경로는 '/'로 시작해야 합니다 (200자 이내)."
    if (f.roles.length === 0) return '보여줄 역할을 1개 이상 선택하세요.'
  }
  return ''
}

export default function MenusPage() {
  const [menus, setMenus] = useState<AdminMenu[] | null>(null)
  const [loadError, setLoadError] = useState(false)
  const [reloadKey, setReloadKey] = useState(0)
  const [busy, setBusy] = useState(false)
  const [form, setForm] = useState<Form | null>(null)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  useEffect(() => {
    let cancelled = false
    fetchAdminMenus()
      .then((result) => { if (!cancelled) { setMenus(result); setLoadError(false) } })
      .catch(() => { if (!cancelled) setLoadError(true) })
    return () => { cancelled = true }
  }, [reloadKey])

  const run = useCallback(async (action: () => Promise<void>, fallback: string): Promise<boolean> => {
    if (busy) return false
    setBusy(true)
    setError('')
    setNotice('')
    try {
      await action()
      setReloadKey((key) => key + 1)
      window.dispatchEvent(new Event(MENUS_CHANGED_EVENT))
      return true
    } catch (e) {
      setError(e instanceof Error ? e.message : fallback)
      return false
    } finally {
      setBusy(false)
    }
  }, [busy])

  const groups = (menus ?? []).filter((m) => m.group)

  function openCreate(kind: Kind) {
    setError('')
    setNotice('')
    setForm({ ...EMPTY_FORM, kind })
  }

  function openEdit(menu: AdminMenu) {
    setError('')
    setNotice('')
    setForm({
      editingId: menu.id,
      kind: menu.group ? 'group' : 'item',
      name: menu.name,
      url: menu.url ?? '',
      icon: menu.icon ?? '',
      parentId: menu.parentId === null ? '' : String(menu.parentId),
      originalParentId: menu.parentId,
      roles: menu.roles,
      protectedMenu: menu.protectedMenu,
    })
  }

  function patchForm(patch: Partial<Form>) {
    setForm((prev) => (prev ? { ...prev, ...patch } : prev))
    setError('')
  }

  function toggleRole(role: ShopRole) {
    if (!form) return
    patchForm({ roles: form.roles.includes(role) ? form.roles.filter((r) => r !== role) : [...form.roles, role] })
  }

  async function handleSubmit() {
    if (!form) return
    const message = validate(form)
    if (message) {
      setError(message)
      return
    }
    const input = {
      name: form.name.trim(),
      url: form.kind === 'item' ? form.url.trim() : undefined,
      icon: form.icon || undefined,
      parentId: form.kind === 'item' && form.parentId ? Number(form.parentId) : undefined,
      roles: form.kind === 'item' ? form.roles : [],
    }
    const editingId = form.editingId
    const movesToTop = editingId !== null && form.kind === 'item' && form.originalParentId !== null && !form.parentId
    const ok = await run(
      async () => {
        if (editingId === null) {
          await createAdminMenu(input)
          return
        }
        await updateAdminMenu(editingId, input)
        if (movesToTop) {
          const topCount = (menus ?? []).length
          await reorderAdminMenus([{ id: editingId, parentId: null, sortOrder: topCount + 1 }])
        }
      },
      '메뉴를 저장하지 못했습니다.',
    )
    if (ok) {
      setForm(null)
      setNotice('저장했습니다.')
    }
  }

  async function handleDelete(menu: AdminMenu) {
    if (!window.confirm(`'${menu.name}' 메뉴를 삭제할까요?`)) return
    const ok = await run(() => deleteAdminMenu(menu.id), '메뉴를 삭제하지 못했습니다.')
    if (ok) setNotice('삭제했습니다.')
  }

  async function handleMove(siblings: AdminMenu[], index: number, delta: -1 | 1) {
    const target = index + delta
    if (target < 0 || target >= siblings.length) return
    const next = [...siblings]
    ;[next[index], next[target]] = [next[target], next[index]]
    await run(
      () => reorderAdminMenus(next.map((m, i) => ({ id: m.id, parentId: m.parentId, sortOrder: i + 1 }))),
      '순서를 바꾸지 못했습니다.',
    )
  }

  function renderRow(menu: AdminMenu, siblings: AdminMenu[], index: number, nested: boolean) {
    return (
      <div
        key={menu.id}
        className={cn('flex flex-wrap items-center gap-2 border-b px-3 py-2.5 last:border-b-0', nested && 'pl-9')}
      >
        <MenuIcon icon={menu.icon} className="h-4 w-4 shrink-0 text-gray-500" />
        <div className="min-w-40 flex-1">
          <p className="text-sm font-medium">
            {menu.name}
            {menu.group && <span className="ml-1.5 text-xs font-normal text-gray-400">(그룹)</span>}
          </p>
          {menu.url && <p className="font-mono text-xs text-gray-500">{menu.url}</p>}
        </div>
        <div className="flex flex-wrap gap-1">
          {menu.roles.map((r) => (
            <Badge key={r} className="whitespace-nowrap bg-green-50 text-green-700">{ROLE_LABEL[r]}</Badge>
          ))}
          {menu.protectedMenu && <Badge className="whitespace-nowrap bg-amber-100 text-amber-700">보호됨</Badge>}
        </div>
        <div className="flex items-center gap-1">
          <Button size="icon-sm" variant="outline" aria-label="위로" disabled={busy || index === 0}
            onClick={() => handleMove(siblings, index, -1)}>
            <ArrowUp className="h-3.5 w-3.5" />
          </Button>
          <Button size="icon-sm" variant="outline" aria-label="아래로" disabled={busy || index === siblings.length - 1}
            onClick={() => handleMove(siblings, index, 1)}>
            <ArrowDown className="h-3.5 w-3.5" />
          </Button>
          <Button size="sm" variant="outline" disabled={busy} onClick={() => openEdit(menu)}>수정</Button>
          <Button size="sm" variant="outline" disabled={busy || menu.protectedMenu} onClick={() => handleDelete(menu)}>
            삭제
          </Button>
        </div>
      </div>
    )
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h1 className="text-xl font-bold">메뉴 관리</h1>
        <div className="flex gap-2">
          <Button size="sm" variant="outline" disabled={busy} onClick={() => openCreate('item')}>메뉴 추가</Button>
          <Button size="sm" variant="outline" disabled={busy} onClick={() => openCreate('group')}>그룹 추가</Button>
        </div>
      </div>
      <p className="text-xs text-gray-500">
        역할별로 사이드바에 보일 메뉴를 관리합니다. 그룹은 하위 메뉴를 묶는 폴더이며, 보이는 하위 메뉴가 없으면 숨겨집니다.
        메뉴 노출은 화면 표시용이며 접근 권한은 별도로 적용됩니다.
      </p>

      {notice && <p className="text-xs text-green-700">{notice}</p>}

      {form && (
        <Card>
          <CardContent className="space-y-3">
            <p className="text-sm font-medium">
              {form.editingId === null ? (form.kind === 'group' ? '그룹 추가' : '메뉴 추가') : form.kind === 'group' ? '그룹 수정' : '메뉴 수정'}
            </p>
            <div className="grid gap-2 sm:grid-cols-2">
              <Input
                placeholder="이름"
                aria-label="이름"
                maxLength={100}
                value={form.name}
                disabled={busy}
                onChange={(e) => patchForm({ name: e.target.value })}
              />
              {form.kind === 'item' && (
                <Input
                  placeholder="경로 (예: /orders)"
                  aria-label="경로"
                  maxLength={200}
                  value={form.url}
                  disabled={busy || form.protectedMenu}
                  onChange={(e) => patchForm({ url: e.target.value })}
                />
              )}
              <select
                aria-label="아이콘"
                className={SELECT_CLASS}
                value={form.icon}
                disabled={busy}
                onChange={(e) => patchForm({ icon: e.target.value })}
              >
                <option value="">아이콘 없음</option>
                {ICON_KEYS.map((k) => <option key={k} value={k}>{k}</option>)}
              </select>
              {form.kind === 'item' && (
                <select
                  aria-label="상위 그룹"
                  className={SELECT_CLASS}
                  value={form.parentId}
                  disabled={busy}
                  onChange={(e) => patchForm({ parentId: e.target.value })}
                >
                  <option value="">최상위</option>
                  {groups.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
                </select>
              )}
            </div>
            {form.kind === 'item' && (
              <div className="flex flex-wrap items-center gap-3">
                <span className="text-xs font-medium text-gray-600">보여줄 역할</span>
                {ROLES.map((r) => (
                  <label key={r.value} className="flex items-center gap-1.5 text-sm">
                    <input
                      type="checkbox"
                      checked={form.roles.includes(r.value)}
                      disabled={busy || (form.protectedMenu && r.value === 'SUPER_ADMIN')}
                      onChange={() => toggleRole(r.value)}
                    />
                    {r.label}
                  </label>
                ))}
              </div>
            )}
            {form.protectedMenu && (
              <p className="text-xs text-amber-700">
                이 메뉴는 메뉴 관리 화면으로 들어오는 유일한 길이라 경로 변경, 삭제, 슈퍼관리자 제외를 할 수 없습니다.
              </p>
            )}
            {error && <p className="text-xs text-red-500">{error}</p>}
            <div className="flex items-center gap-2">
              <Button size="sm" className="bg-green-700 hover:bg-green-800" disabled={busy} onClick={handleSubmit}>
                {busy ? '저장 중...' : '저장'}
              </Button>
              <Button size="sm" variant="ghost" disabled={busy} onClick={() => { setForm(null); setError('') }}>취소</Button>
            </div>
          </CardContent>
        </Card>
      )}

      {!form && error && <p className="text-xs text-red-500">{error}</p>}

      <Card>
        <CardContent className="p-0">
          {loadError ? (
            <p className="py-8 text-center text-sm text-red-500">메뉴를 불러오지 못했습니다.</p>
          ) : menus === null ? (
            <div className="space-y-2 p-4">
              <Skeleton className="h-10 w-full" />
              <Skeleton className="h-10 w-full" />
              <Skeleton className="h-10 w-full" />
            </div>
          ) : menus.length === 0 ? (
            <p className="py-8 text-center text-sm text-gray-400">등록된 메뉴가 없습니다.</p>
          ) : (
            menus.map((menu, index) => (
              <div key={menu.id}>
                {renderRow(menu, menus, index, false)}
                {menu.children.map((child, i) => renderRow(child, menu.children, i, true))}
              </div>
            ))
          )}
        </CardContent>
      </Card>
    </div>
  )
}
