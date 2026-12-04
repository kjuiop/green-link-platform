'use client'

import { useEffect, useRef, useState } from 'react'
import { ArrowUp, ImagePlus, Loader2, X } from 'lucide-react'
import { getDemoSamples } from '@/lib/api/wreathApi'
import { useDemoVisible } from '@/lib/demo'

// shop-api 읽기 입력 상한과 같다
const MAX_LENGTH = 2000
const LOADING_MESSAGES = ['내용을 읽고 있어요…', '장소와 일시를 찾고 있어요…', '거의 다 됐어요…']

function LoadingMessage() {
  const [index, setIndex] = useState(0)

  useEffect(() => {
    const timer = setInterval(() => {
      setIndex((current) => Math.min(current + 1, LOADING_MESSAGES.length - 1))
    }, 500)
    return () => clearInterval(timer)
  }, [])

  return (
    <p className="flex items-center gap-2 text-sm text-gray-500" role="status">
      <Loader2 className="size-4 animate-spin" aria-hidden />
      {LOADING_MESSAGES[index]}
    </p>
  )
}

interface PasteBoxProps {
  value: string
  onChange: (value: string) => void
  imageName: string | null
  onImageChange: (name: string | null) => void
  onSubmit: () => void
  loading: boolean
}

export function PasteBox({ value, onChange, imageName, onImageChange, onSubmit, loading }: PasteBoxProps) {
  const samples = getDemoSamples()
  const demoVisible = useDemoVisible()
  const fileInput = useRef<HTMLInputElement>(null)
  const canSubmit = (value.trim().length > 0 || !!imageName) && !loading

  return (
    <div>
      <div className="rounded-2xl border border-gray-300 bg-white p-3 shadow-sm lg:rounded-3xl lg:p-4 lg:shadow-md focus-within:border-brand-500 focus-within:ring-2 focus-within:ring-brand-100">
        <textarea
          value={value}
          onChange={(e) => onChange(e.target.value.slice(0, MAX_LENGTH))}
          disabled={loading}
          rows={4}
          placeholder="부고·청첩장 링크나 문자 내용을 붙여넣으세요"
          aria-label="부고·청첩장 링크 또는 문자 내용"
          className="w-full resize-none bg-transparent text-base outline-none placeholder:text-gray-400"
        />
        {imageName && (
          <p className="mb-1 flex w-fit max-w-full items-center gap-1 rounded-full bg-gray-100 py-1 pl-3 pr-1.5 text-xs text-gray-700">
            <span className="truncate">{imageName}</span>
            <button
              type="button"
              onClick={() => onImageChange(null)}
              disabled={loading}
              aria-label="첨부한 이미지 제거"
              className="flex size-5 shrink-0 items-center justify-center rounded-full"
            >
              <X className="size-3.5" aria-hidden />
            </button>
          </p>
        )}
        <div className="flex items-center justify-between pt-1">
          <div className="flex items-center gap-2">
            <input
              ref={fileInput}
              type="file"
              accept="image/*"
              className="hidden"
              onChange={(e) => {
                onImageChange(e.target.files?.[0]?.name ?? null)
                e.target.value = ''
              }}
            />
            <button
              type="button"
              onClick={() => fileInput.current?.click()}
              disabled={loading}
              aria-label="캡처 이미지 첨부"
              className="flex size-10 items-center justify-center rounded-full text-gray-500 disabled:opacity-50"
            >
              <ImagePlus className="size-5" aria-hidden />
            </button>
            <span className="text-xs text-gray-400">
              {value.length}/{MAX_LENGTH}
            </span>
          </div>
          <button
            type="button"
            onClick={onSubmit}
            disabled={!canSubmit}
            aria-label="내용 읽기"
            className="flex size-10 items-center justify-center rounded-full bg-brand-600 text-white disabled:bg-gray-300"
          >
            {loading ? <Loader2 className="size-5 animate-spin" aria-hidden /> : <ArrowUp className="size-5" aria-hidden />}
          </button>
        </div>
      </div>

      <div className="mt-3 min-h-6">{loading && <LoadingMessage />}</div>

      {demoVisible && (
        <div className="mt-2">
          <p className="mb-2 text-xs text-gray-500">예시로 입력해 보기 (데모 · dev 에서만 보임)</p>
          <div className="flex flex-wrap gap-2">
            {samples.map((sample) => (
              <button
                key={sample.label}
                type="button"
                disabled={loading}
                onClick={() => onChange(sample.text)}
                className="rounded-full bg-gray-100 px-3 py-1.5 text-xs font-medium text-gray-700 disabled:opacity-50"
              >
                {sample.label}
              </button>
            ))}
          </div>
        </div>
      )}
    </div>
  )
}
