'use client'

import { useEffect, useState } from 'react'
import { loadRegions } from '@/lib/api/wreathApi'
import type { RegionOption } from '@/types/wreath'

interface RegionsState {
  options: RegionOption[]
  loading: boolean
  failed: boolean
}

/** 주문 가능한 지역 목록. 처음 한 번 불러오고 이후는 보관한 값을 쓴다. */
export function useRegions(): RegionsState {
  const [state, setState] = useState<RegionsState>({ options: [], loading: true, failed: false })
  useEffect(() => {
    let cancelled = false
    loadRegions()
      .then((options) => {
        if (!cancelled) setState({ options, loading: false, failed: false })
      })
      .catch(() => {
        if (!cancelled) setState({ options: [], loading: false, failed: true })
      })
    return () => {
      cancelled = true
    }
  }, [])
  return state
}
