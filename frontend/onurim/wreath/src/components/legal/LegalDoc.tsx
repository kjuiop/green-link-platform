import { StepHeader } from '@/components/Header'

export type LegalSection = { id: string; title: string; body: React.ReactNode }

/** 처리방침·약관 공통 레이아웃: 시행일, 목차, 번호 붙은 섹션. 로그인·주문 상태 없이 열린다. */
export function LegalDoc({
  title,
  effectiveDate,
  intro,
  sections,
}: {
  title: string
  effectiveDate: string
  intro: React.ReactNode
  sections: LegalSection[]
}) {
  return (
    <>
      <StepHeader title={title} backHref="/" />
      <main className="flex-1 px-5 pb-16 pt-4 text-sm leading-relaxed text-gray-700">
        <p className="text-xs text-gray-500">시행일 {effectiveDate}</p>
        <div className="mt-3 space-y-2">{intro}</div>
        <nav aria-label="목차" className="mt-5 rounded-xl bg-gray-50 p-4">
          <ol className="space-y-1">
            {sections.map((section, index) => (
              <li key={section.id}>
                <a href={`#${section.id}`} className="text-gray-600 underline-offset-2 hover:underline">
                  {index + 1}. {section.title}
                </a>
              </li>
            ))}
          </ol>
        </nav>
        {sections.map((section, index) => (
          <section key={section.id} id={section.id} className="mt-8 scroll-mt-20">
            <h2 className="mb-2 text-base font-semibold text-gray-900">
              {index + 1}. {section.title}
            </h2>
            <div className="space-y-2">{section.body}</div>
          </section>
        ))}
      </main>
    </>
  )
}

/** 가로로 넓은 표는 모바일에서 가로 스크롤. */
export function LegalTable({ head, rows }: { head: string[]; rows: React.ReactNode[][] }) {
  return (
    <div className="overflow-x-auto">
      <table className="w-full min-w-[32rem] border-collapse text-left text-xs">
        <thead>
          <tr className="bg-gray-50">
            {head.map((cell) => (
              <th key={cell} className="border border-gray-200 px-2 py-2 font-semibold text-gray-800">
                {cell}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row, rowIndex) => (
            <tr key={rowIndex}>
              {row.map((cell, cellIndex) => (
                <td key={cellIndex} className="border border-gray-200 px-2 py-2 align-top">
                  {cell}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

export function Bullets({ items }: { items: React.ReactNode[] }) {
  return (
    <ul className="list-disc space-y-1 pl-5">
      {items.map((item, index) => (
        <li key={index}>{item}</li>
      ))}
    </ul>
  )
}
