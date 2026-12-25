'use client'

import { useState } from 'react'
import { Button } from '@/components/ui/button'

/** 카카오 우편번호(#1140). t1.daumcdn.net 은 2026년 말 종료 — 새 CDN 을 쓴다 */
const SCRIPT_SRC = 'https://t1.kakaocdn.net/mapjsapi/bundle/postcode/prod/postcode.v2.js'

interface PostcodeData {
  zonecode: string
  roadAddress: string
  jibunAddress: string
  userSelectedType: 'R' | 'J'
}

type PostcodeCtor = new (options: { oncomplete: (data: PostcodeData) => void }) => { open: () => void }

/** 새 스크립트는 window.kakao 를 만들고 window.daum 도 같은 객체로 둔다 */
interface PostcodeWindow {
  kakao?: { Postcode?: PostcodeCtor }
  daum?: { Postcode?: PostcodeCtor }
}

function postcodeCtor(): PostcodeCtor | undefined {
  const w = window as PostcodeWindow
  return w.kakao?.Postcode ?? w.daum?.Postcode
}

let loading: Promise<void> | null = null

/** 카카오 우편번호 스크립트를 한 번만 불러온다 */
function loadPostcode(): Promise<void> {
  if (postcodeCtor()) return Promise.resolve()
  if (!loading) {
    loading = new Promise<void>((resolve, reject) => {
      const script = document.createElement('script')
      script.src = SCRIPT_SRC
      script.async = true
      script.onload = () => resolve()
      script.onerror = () => {
        loading = null
        reject(new Error('postcode'))
      }
      document.head.appendChild(script)
    })
  }
  return loading
}

export interface AddressResult {
  postalCode: string
  address: string
}

/**
 * 주소 검색 버튼(#1138). 카카오 우편번호 서비스를 새 창으로 띄워 우편번호·주소를 돌려준다.
 * 모달 위에서도 겹치지 않도록 레이어가 아닌 팝업 창을 쓴다. 상세주소는 부르는 쪽에서 직접 입력받는다.
 */
export function AddressSearchButton({ onSelect }: { onSelect: (result: AddressResult) => void }) {
  const [failed, setFailed] = useState(false)

  async function open() {
    try {
      await loadPostcode()
      setFailed(false)
      const Postcode = postcodeCtor()
      if (!Postcode) throw new Error('postcode')
      new Postcode({
        oncomplete: (d) => {
          const address = d.userSelectedType === 'J' ? d.jibunAddress : d.roadAddress || d.jibunAddress
          onSelect({ postalCode: d.zonecode, address })
        },
      }).open()
    } catch {
      setFailed(true)
    }
  }

  return (
    <span className="inline-flex items-center gap-2">
      <Button type="button" size="sm" variant="outline" onClick={open}>주소 검색</Button>
      {failed && <span className="text-xs text-red-600">주소 검색을 열지 못했어요. 직접 입력해 주세요.</span>}
    </span>
  )
}
