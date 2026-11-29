import type { AdminMenu, MenuInput, MenuItem, MenuPlacementInput } from '@/types/menu'
import { apiFetch } from './client'

export function fetchMenus(): Promise<MenuItem[]> {
  return apiFetch<MenuItem[]>('/api/menus')
}

export function fetchAdminMenus(): Promise<AdminMenu[]> {
  return apiFetch<AdminMenu[]>('/api/admin/menus')
}

export function createAdminMenu(input: MenuInput): Promise<{ id: number }> {
  return apiFetch<{ id: number }>('/api/admin/menus', { method: 'POST', body: input })
}

export function updateAdminMenu(id: number, input: MenuInput): Promise<void> {
  return apiFetch<void>(`/api/admin/menus/${id}`, { method: 'PUT', body: input })
}

export function deleteAdminMenu(id: number): Promise<void> {
  return apiFetch<void>(`/api/admin/menus/${id}`, { method: 'DELETE' })
}

export function reorderAdminMenus(items: MenuPlacementInput[]): Promise<void> {
  return apiFetch<void>('/api/admin/menus/order', { method: 'PUT', body: { items } })
}
