import { createElement } from 'react'
import {
  Boxes,
  Building2,
  History,
  KeyRound,
  LayoutDashboard,
  Link2,
  ListTree,
  Package,
  Settings,
  ShoppingCart,
  Sparkles,
  Store,
  Tag,
  TrendingUp,
  UserCog,
  Users,
  Wallet,
  type LucideIcon,
} from 'lucide-react'

export const ICON_MAP: Record<string, LucideIcon> = {
  dashboard: LayoutDashboard,
  orders: ShoppingCart,
  customers: Users,
  products: Package,
  'onurim-products': Boxes,
  shop: Store,
  settings: Settings,
  brands: Tag,
  admins: UserCog,
  onurim: Link2,
  menus: ListTree,
  companies: Building2,
  'site-settings': KeyRound,
  // #1157 비어 있으면 톱니바퀴(설정)로 보여 겹치던 메뉴들
  ledger: TrendingUp,
  deposits: Wallet,
  'audit-logs': History,
  ai: Sparkles,
}

export const ICON_KEYS = Object.keys(ICON_MAP)


export const MENUS_CHANGED_EVENT = 'shop-admin-menus-changed'

export function MenuIcon({ icon, className }: { icon: string | null | undefined; className?: string }) {
  return createElement((icon && ICON_MAP[icon]) || Settings, { className })
}
