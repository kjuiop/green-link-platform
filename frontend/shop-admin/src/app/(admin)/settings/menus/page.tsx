'use client'

import { useCallback, useEffect, useState } from 'react'
import { ChevronRight } from 'lucide-react'
import { DualList } from '@/components/menu/DualList'
import { Skeleton } from '@/components/ui/skeleton'
import {
  createAdminMenu,
  deleteAdminMenu,
  fetchAdminMenus,
  reorderAdminMenus,
  updateAdminMenu,
} from '@/lib/api/menuApi'
import { ICON_KEYS, MENUS_CHANGED_EVENT } from '@/lib/menuIcons'
import { cn } from '@/lib/utils'
import type { ShopRole } from '@/types/auth'
import type { AdminMenu } from '@/types/menu'

const ALL_ROLES: ShopRole[] = ['SUPER_ADMIN', 'PARTNER_ADMIN', 'BRAND_ADMIN']
const ROLE_LABEL: Record<ShopRole, string> = {
  SUPER_ADMIN: '슈퍼관리자',
  PARTNER_ADMIN: '파트너 관리자',
  BRAND_ADMIN: '브랜드 관리자',
}

const FIELD_CLASS = 'rounded-md border bg-white px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-green-700 disabled:bg-gray-50 disabled:text-gray-400'
const DASHED_BUTTON_CLASS = 'w-full rounded-md border border-dashed px-3 py-2 text-sm text-gray-400 hover:bg-gray-50 hover:text-gray-600 disabled:opacity-50'

type Kind = 'item' | 'group'
interface Form {
  editingId: number | null
  kind: Kind
  name: string
  url: string
  icon: string
  parentId: string
  originalParentId: number | null
  sortOrder: number
  roles: ShopRole[]
  /** 한 줄에 패턴 하나 */
  apiPatterns: string
  protectedMenu: boolean
}

const EMPTY_FORM: Form = {
  editingId: null, kind: 'item', name: '', url: '', icon: '', parentId: '',
  originalParentId: null, sortOrder: 1, roles: [], apiPatterns: '', protectedMenu: false,
}

function bySortOrder(a: AdminMenu, b: AdminMenu): number {
  return a.sortOrder - b.sortOrder
}

function nextSortOrder(siblings: AdminMenu[]): number {
  return siblings.reduce((max, m) => Math.max(max, m.sortOrder), 0) + 1
}

const API_PATTERN = /^((GET|POST|PUT|PATCH|DELETE)\s+)?\/api\/[A-Za-z0-9/_.*{}-]*$/i

function toPatterns(text: string): string[] {
  return text.split('\n').map((l) => l.trim()).filter(Boolean)
}

function validate(f: Form): string {
  if (!f.name.trim() || f.name.length > 100) return '이름을 입력하세요 (100자 이내).'
  if (f.kind === 'item') {
    if (!f.url.startsWith('/') || f.url.length > 200) return "URL은 '/'로 시작해야 합니다 (200자 이내)."
    if (f.roles.length === 0) return '접근 권한을 1개 이상 활성화하세요.'
    const patterns = toPatterns(f.apiPatterns)
    if (patterns.length > 20) return 'API 경로는 메뉴당 20개까지 넣을 수 있어요.'
    const bad = patterns.find((p) => !API_PATTERN.test(p))
    if (bad) return `API 경로 형식을 확인하세요: ${bad}`
  }
  return ''
}

export default function MenusPage() {
  const [menus, setMenus] = useState<AdminMenu[] | null>(null)
  const [loadError, setLoadError] = useState(false)
  const [reloadKey, setReloadKey] = useState(0)
  const [busy, setBusy] = useState(false)
  const [form, setForm] = useState<Form>(EMPTY_FORM)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  useEffect(() => {
    let cancelled = false
    fetchAdminMenus()
      .then((result) => {
        if (cancelled) return
        setMenus(result)
        setLoadError(false)
        setForm((prev) => (prev.editingId === null && prev.name === '' && prev.url === '' ? { ...prev, sortOrder: nextSortOrder(result) } : prev))
      })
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

  const topLevel = [...(menus ?? [])].sort(bySortOrder)
  const groups = topLevel.filter((m) => m.group)

  function openCreate(kind: Kind, parent?: AdminMenu) {
    setError('')
    setNotice('')
    const siblings = parent ? parent.children : menus ?? []
    setForm({ ...EMPTY_FORM, kind, parentId: parent ? String(parent.id) : '', sortOrder: nextSortOrder(siblings) })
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
      sortOrder: menu.sortOrder,
      roles: [...menu.roles],
      apiPatterns: (menu.apiPatterns ?? []).join('\n'),
      protectedMenu: menu.protectedMenu,
    })
  }

  function patchForm(patch: Partial<Form>) {
    setForm((prev) => ({ ...prev, ...patch }))
    setError('')
  }

  async function handleSave() {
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
      sortOrder: form.sortOrder,
      roles: form.kind === 'item' ? form.roles : [],
      apiPatterns: form.kind === 'item' ? toPatterns(form.apiPatterns) : [],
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
          await reorderAdminMenus([{ id: editingId, parentId: null, sortOrder: form.sortOrder }])
        }
      },
      '메뉴를 저장하지 못했습니다.',
    )
    if (ok) {
      setForm(EMPTY_FORM)
      setNotice('저장했습니다.')
    }
  }

  async function handleDelete() {
    if (form.editingId === null || form.protectedMenu) return
    if (!window.confirm(`'${form.name}' 메뉴를 삭제할까요?`)) return
    const id = form.editingId
    const ok = await run(() => deleteAdminMenu(id), '메뉴를 삭제하지 못했습니다.')
    if (ok) {
      setForm(EMPTY_FORM)
      setNotice('삭제했습니다.')
    }
  }

  function treeButton(menu: AdminMenu, nested: boolean) {
    const selected = form.editingId === menu.id
    return (
      <button
        type="button"
        disabled={busy}
        onClick={() => openEdit(menu)}
        className={cn(
          'flex w-full items-center gap-1 rounded text-left text-sm transition-colors',
          nested ? 'px-3 py-1.5' : 'px-3 py-2',
          selected
            ? 'bg-green-50 font-medium text-green-700'
            : nested ? 'text-gray-500 hover:bg-gray-50' : 'text-gray-600 hover:bg-gray-50',
        )}
      >
        {nested && <ChevronRight className="h-3 w-3 shrink-0 text-gray-300" />}
        {menu.name}
        {menu.group && <span className="text-xs font-normal text-gray-400">(그룹)</span>}
        {!menu.group && (
          <span className={cn('ml-auto text-xs font-normal', (menu.apiPatterns ?? []).length ? 'text-gray-400' : 'text-amber-600')}>
            API {(menu.apiPatterns ?? []).length}
          </span>
        )}
      </button>
    )
  }

  const editingGroup = form.editingId !== null && form.kind === 'group'
  const formTitle = form.editingId !== null
    ? (form.kind === 'group' ? '그룹 수정' : '메뉴 수정')
    : form.kind === 'group' ? '그룹 추가' : form.parentId ? '하위 메뉴 추가' : '메뉴 추가'
  const editingMenu = form.editingId === null ? null
    : [...(menus ?? []), ...(menus ?? []).flatMap((m) => m.children)].find((m) => m.id === form.editingId) ?? null

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-xl font-bold">메뉴 관리</h1>
        <p className="mt-0.5 text-sm text-gray-500">
          사이드바 메뉴 구성 및 권한별 접근을 관리합니다. 그룹은 하위 메뉴를 묶는 폴더이며, 보이는 하위 메뉴가 없으면 숨겨집니다.
          메뉴 노출은 화면 표시용이며 접근 권한은 별도로 적용됩니다.
        </p>
      </div>

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
        <div className="rounded-lg border bg-white">
          <div className="border-b px-4 py-3">
            <h2 className="text-sm font-semibold">메뉴 트리</h2>
          </div>
          <div className="p-3">
            {loadError ? (
              <p className="px-3 py-4 text-center text-sm text-red-500">메뉴를 불러오지 못했습니다.</p>
            ) : menus === null ? (
              <div className="space-y-2">
                <Skeleton className="h-8 w-full" />
                <Skeleton className="h-8 w-full" />
                <Skeleton className="h-8 w-full" />
              </div>
            ) : (
              <ul className="space-y-0.5">
                {topLevel.map((menu) => (
                  <li key={menu.id}>
                    {treeButton(menu, false)}
                    {menu.children.length > 0 && (
                      <ul className="ml-4 border-l pl-2">
                        {[...menu.children].sort(bySortOrder).map((child) => (
                          <li key={child.id}>{treeButton(child, true)}</li>
                        ))}
                      </ul>
                    )}
                  </li>
                ))}
              </ul>
            )}
            <div className="mt-3 space-y-2">
              <button type="button" disabled={busy} onClick={() => openCreate('item')} className={DASHED_BUTTON_CLASS}>
                + 최상위 메뉴 추가
              </button>
              <button type="button" disabled={busy} onClick={() => openCreate('group')} className={DASHED_BUTTON_CLASS}>
                + 그룹 추가
              </button>
            </div>
          </div>
        </div>

        <div className="rounded-lg border bg-white lg:col-span-2">
          <div className="border-b px-4 py-3">
            <h2 className="text-sm font-semibold">{formTitle}</h2>
          </div>
          <div className="space-y-4 p-4">
            {notice && <p className="text-sm text-green-700">{notice}</p>}

            <div className="space-y-1">
              <label htmlFor="menu-name" className="block text-xs font-medium text-gray-500">이름</label>
              <input
                id="menu-name"
                type="text"
                placeholder="메뉴 이름"
                maxLength={100}
                value={form.name}
                disabled={busy}
                onChange={(e) => patchForm({ name: e.target.value })}
                className={cn('w-full', FIELD_CLASS)}
              />
            </div>

            {form.kind === 'item' && (
              <div className="space-y-1">
                <label htmlFor="menu-url" className="block text-xs font-medium text-gray-500">URL</label>
                <input
                  id="menu-url"
                  type="text"
                  placeholder="/path"
                  maxLength={200}
                  value={form.url}
                  disabled={busy || form.protectedMenu}
                  onChange={(e) => patchForm({ url: e.target.value })}
                  className={cn('w-full', FIELD_CLASS)}
                />
              </div>
            )}

            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-1">
                <label htmlFor="menu-icon" className="block text-xs font-medium text-gray-500">아이콘</label>
                <select
                  id="menu-icon"
                  value={form.icon}
                  disabled={busy}
                  onChange={(e) => patchForm({ icon: e.target.value })}
                  className={cn('w-full', FIELD_CLASS)}
                >
                  <option value="">아이콘 없음</option>
                  {ICON_KEYS.map((k) => <option key={k} value={k}>{k}</option>)}
                </select>
              </div>
              {form.kind === 'item' && (
                <div className="space-y-1">
                  <label htmlFor="menu-parent" className="block text-xs font-medium text-gray-500">상위 그룹</label>
                  <select
                    id="menu-parent"
                    value={form.parentId}
                    disabled={busy}
                    onChange={(e) => patchForm({ parentId: e.target.value })}
                    className={cn('w-full', FIELD_CLASS)}
                  >
                    <option value="">최상위</option>
                    {groups.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
                  </select>
                </div>
              )}
            </div>

            <div className="space-y-1">
              <label htmlFor="menu-sort" className="block text-xs font-medium text-gray-500">정렬 순서</label>
              <input
                id="menu-sort"
                type="number"
                value={form.sortOrder}
                disabled={busy}
                onChange={(e) => patchForm({ sortOrder: Number(e.target.value) })}
                className={cn('w-24', FIELD_CLASS)}
              />
            </div>

            {form.kind === 'item' && (
              <DualList
                key={form.editingId ?? 'new'}
                label="접근 권한"
                all={ALL_ROLES}
                labels={ROLE_LABEL}
                value={form.roles}
                onChange={(roles) => patchForm({ roles })}
                lockedValues={form.protectedMenu ? ['SUPER_ADMIN'] : []}
                disabled={busy}
              />
            )}

            {form.kind === 'item' && (
              <div className="space-y-1">
                <label htmlFor="menu-api" className="block text-xs font-medium text-gray-500">API 경로</label>
                <textarea
                  id="menu-api"
                  rows={4}
                  value={form.apiPatterns}
                  disabled={busy}
                  onChange={(e) => patchForm({ apiPatterns: e.target.value })}
                  placeholder={'/api/brands/*/customers/**\nGET /api/brands/*/dashboard'}
                  className={cn('w-full font-mono text-xs', FIELD_CLASS)}
                />
                <p className="text-xs text-gray-400">
                  한 줄에 하나. 이 메뉴의 접근 권한이 없는 역할은 이 API 를 쓸 수 없어요(서버에서 거절).
                  메서드(GET·POST·PUT·PATCH·DELETE)를 앞에 쓰면 그 메서드만, <code>*</code> 는 한 칸, <code>**</code> 는 여러 칸.
                  여러 메뉴에 같은 경로가 있으면 하나라도 권한이 있으면 허용돼요.
                </p>
              </div>
            )}

            {form.protectedMenu && (
              <p className="text-xs text-amber-700">
                이 메뉴는 메뉴 관리 화면으로 들어오는 유일한 길이라 URL 변경, 삭제, 슈퍼관리자 제외를 할 수 없습니다.
              </p>
            )}

            {error && <p className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-600">{error}</p>}

            <div className="flex items-center gap-2 border-t pt-4">
              {editingGroup && editingMenu && (
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => openCreate('item', editingMenu)}
                  className="rounded-md border px-3 py-2 text-sm text-gray-500 hover:bg-gray-50 disabled:opacity-50"
                >
                  하위 메뉴 추가
                </button>
              )}
              <div className="ml-auto flex gap-2">
                {form.editingId !== null && (
                  <button
                    type="button"
                    onClick={handleDelete}
                    disabled={busy || form.protectedMenu}
                    className="rounded-md bg-red-50 px-4 py-2 text-sm font-medium text-red-600 hover:bg-red-100 disabled:opacity-50"
                  >
                    삭제
                  </button>
                )}
                <button
                  type="button"
                  onClick={handleSave}
                  disabled={busy || !form.name.trim()}
                  className="rounded-md bg-green-700 px-4 py-2 text-sm font-medium text-white hover:bg-green-800 disabled:opacity-50"
                >
                  {busy ? '저장 중…' : '저장'}
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  )
}
