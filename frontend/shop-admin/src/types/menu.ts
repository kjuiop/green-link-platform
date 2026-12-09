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
  /** 이 메뉴가 쓰는 API 경로 — 역할에 메뉴가 없으면 서버가 거절(#1064) */
  apiPatterns: string[]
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
  apiPatterns?: string[]
}

export interface MenuPlacementInput {
  id: number
  parentId: number | null
  sortOrder: number
}
