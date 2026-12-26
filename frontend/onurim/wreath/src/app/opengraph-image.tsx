import { ImageResponse } from 'next/og'
import { BRAND_NAME } from '@/lib/brand'

// 기본 글꼴엔 한글이 없어 이미지엔 로고와 영문 이름만 그린다(한글 제목·설명은 og:title·og:description).
export const alt = BRAND_NAME
export const size = { width: 1200, height: 630 }
export const contentType = 'image/png'

const PETALS = [
  [32, 20],
  [44, 29],
  [39.5, 43],
  [24.5, 43],
  [20, 29],
]

export default function OpengraphImage() {
  return new ImageResponse(
    (
      <div
        style={{
          width: '100%',
          height: '100%',
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          justifyContent: 'center',
          background: '#2f7552',
          color: '#ffffff',
        }}
      >
        <svg width="260" height="260" viewBox="0 0 64 64">
          {PETALS.map(([cx, cy]) => (
            <circle key={`${cx}-${cy}`} cx={cx} cy={cy} r="9" fill="#ffffff" />
          ))}
          <circle cx="32" cy="32" r="7" fill="#f3c34a" />
        </svg>
        <div style={{ marginTop: 36, fontSize: 104, fontWeight: 700, letterSpacing: -2 }}>{BRAND_NAME}</div>
      </div>
    ),
    size,
  )
}
