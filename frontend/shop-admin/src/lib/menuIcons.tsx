import { createElement } from 'react'
import {
  Boxes,
  Building2,
  KeyRound,
  LayoutDashboard,
  Link2,
  ListTree,
  MessageSquareText,
  Package,
  Settings,
  ShoppingCart,
  Store,
  Tag,
  UserCog,
  Users,
  type LucideIcon,
} from 'lucide-react'

export const ICON_MAP: Record<string, LucideIcon> = {
  dashboard: LayoutDashboard,
  orders: ShoppingCart,
  customers: Users,
  conversations: MessageSquareText,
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
}

export const ICON_KEYS = Object.keys(ICON_MAP)


export const MENUS_CHANGED_EVENT = 'shop-admin-menus-changed'

export function MenuIcon({ icon, className }: { icon: string | null | undefined; className?: string }) {
  return createElement((icon && ICON_MAP[icon]) || Settings, { className })
}
