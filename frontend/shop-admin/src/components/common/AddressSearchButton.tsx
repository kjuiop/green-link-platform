'use client'

import { useState } from 'react'
import { Button } from '@/components/ui/button'

const SCRIPT_SRC = 'https://t1.daumcdn.net/mapjsapi/bundle/postcode/prod/postcode.v2.js'

interface PostcodeData {
  zonecode: string
  roadAddress: string
  jibunAddress: string
  userSelectedType: 'R' | 'J'
}

interface PostcodeWindow {
  daum?: { Postcode: new (options: { oncomplete: (data: PostcodeData) => void }) => { open: () => void } }
}

let loading: Promise<void> | null = null

/** 다음(카카오) 우편번호 스크립트를 한 번만 불러온다 */
function loadPostcode(): Promise<void> {
  if ((window as PostcodeWindow).daum?.Postcode) return Promise.resolve()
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
 * 주소 검색 버튼(#1138). 다음 우편번호 서비스를 새 창으로 띄워 우편번호·주소를 돌려준다.
 * 모달 위에서도 겹치지 않도록 레이어가 아닌 팝업 창을 쓴다. 상세주소는 부르는 쪽에서 직접 입력받는다.
 */
export function AddressSearchButton({ onSelect }: { onSelect: (result: AddressResult) => void }) {
  const [failed, setFailed] = useState(false)

  async function open() {
    try {
      await loadPostcode()
      setFailed(false)
      const Postcode = (window as PostcodeWindow).daum!.Postcode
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
