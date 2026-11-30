import { useRef, useState } from 'react'
import type { OrderView } from '@/lib/api/orderApi'

export interface OrderPopupItem {
  id: string
  zIndex: number
  view?: OrderView
}

export function useOrderPopupStack() {
  const [popups, setPopups] = useState<OrderPopupItem[]>([])
  const nextZ = useRef(1000)

  function open(id: string, view?: OrderView) {
    setPopups((prev) => {
      if (prev.some((p) => p.id === id)) {
        return prev.map((p) => (p.id === id ? { ...p, zIndex: ++nextZ.current } : p))
      }
      return [...prev, { id, zIndex: ++nextZ.current, view }]
    })
  }

  function close(id: string) {
    setPopups((prev) => prev.filter((p) => p.id !== id))
  }

  function focus(id: string) {
    setPopups((prev) => prev.map((p) => (p.id === id ? { ...p, zIndex: ++nextZ.current } : p)))
  }

  return { popups, open, close, focus }
}
