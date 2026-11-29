import type { ShopRole } from '@/types/auth'

export interface MenuItem {
  id: number
  name: string
  url: string | null
  icon: string | null
  children: MenuItem[]
}

export interface AdminMenu {
  id: number
  parentId: number | null
  name: string
  url: string | null
  icon: string | null
  sortOrder: number
  roles: ShopRole[]
  group: boolean
  protectedMenu: boolean
  children: AdminMenu[]
}

export interface MenuInput {
  name: string
  url?: string
  icon?: string
  parentId?: number | null
  sortOrder?: number
  roles: ShopRole[]
}

export interface MenuPlacementInput {
  id: number
  parentId: number | null
  sortOrder: number
}
