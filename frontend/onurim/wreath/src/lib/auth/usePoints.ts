import { useEffect, useState } from 'react'
import { fetchMyPoints } from '@/lib/api/wreathApi'
import { useMember } from '@/lib/auth/authStore'
import type { PointSummary } from '@/types/wreath'

type PointsState = { memberId: string; summary: PointSummary | null; error: boolean }

/** 로그인한 회원의 포인트(서버 원장). 회원이 바뀌면 다시 불러온다. 불러오는 중이면 summary=null, loading=true. */
export function useMyPoints(): { summary: PointSummary | null; loading: boolean; error: boolean } {
  const member = useMember()
  const [state, setState] = useState<PointsState | null>(null)

  useEffect(() => {
    if (!member) return
    let cancelled = false
    fetchMyPoints()
      .then((summary) => !cancelled && setState({ memberId: member.id, summary, error: false }))
      .catch(() => !cancelled && setState({ memberId: member.id, summary: null, error: true }))
    return () => {
      cancelled = true
    }
  }, [member])

  if (!member) return { summary: null, loading: false, error: false }
  const current = state?.memberId === member.id ? state : null
  return { summary: current?.summary ?? null, loading: current === null, error: current?.error ?? false }
}
