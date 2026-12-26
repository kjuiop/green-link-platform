import { DEFAULT_RIBBON_PHRASES } from '@/lib/ribbonPhrases'

/** 누르면 경조문구 칸을 그 문구로 바꾸는 버튼 묶음(#1188). 바꾼 뒤 직접 고칠 수 있다 */
export function RibbonPhraseChips({
  value,
  onPick,
  phrases = DEFAULT_RIBBON_PHRASES,
}: {
  value: string
  onPick: (phrase: string) => void
  phrases?: readonly string[]
}) {
  return (
    <div role="group" aria-label="경조문구 빠른 입력" className="flex flex-wrap gap-1.5">
      {phrases.map((phrase) => {
        const selected = value.trim() === phrase
        return (
          <button
            key={phrase}
            type="button"
            aria-pressed={selected}
            onClick={() => onPick(phrase)}
            className={
              selected
                ? 'rounded border border-green-600 bg-green-50 px-2 py-1 text-xs text-green-700'
                : 'rounded border border-gray-200 bg-gray-50 px-2 py-1 text-xs text-gray-700 hover:border-green-600 hover:bg-green-50 hover:text-green-700'
            }
          >
            {phrase}
          </button>
        )
      })}
    </div>
  )
}
