interface SuggestionChipsProps {
  chips: string[]
  disabled: boolean
  onSend: (text: string) => void
}

export function SuggestionChips({ chips, disabled, onSend }: SuggestionChipsProps) {
  if (chips.length === 0) return null
  return (
    <ul aria-label="추천 질문" className="-mx-4 mb-3 flex gap-2 overflow-x-auto px-4 lg:mx-0 lg:flex-wrap lg:px-0">
      {chips.map((chip) => (
        <li key={chip} className="shrink-0">
          <button
            type="button"
            disabled={disabled}
            onClick={() => onSend(chip)}
            className="rounded-full border border-gray-200 bg-white px-3.5 py-2 text-sm font-medium text-gray-700 hover:bg-gray-50 disabled:opacity-50"
          >
            {chip}
          </button>
        </li>
      ))}
    </ul>
  )
}
