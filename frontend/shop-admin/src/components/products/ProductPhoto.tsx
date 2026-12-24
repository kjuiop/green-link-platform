/**
 * 자체 상품 대표 사진(#1103). S3 사진은 업로드 때 이미 1200px JPEG 로 줄여 두어 next/image 최적화(원격 도메인 설정)를 쓰지 않는다.
 * 사진이 없으면 빈 회색 칸.
 */
export function ProductPhoto({ url, alt, className = '' }: { url: string | null; alt: string; className?: string }) {
  return (
    <div className={`shrink-0 overflow-hidden rounded border border-gray-200 bg-gray-50 ${className}`}>
      {url && (
        // eslint-disable-next-line @next/next/no-img-element -- 위 설명
        <img src={url} alt={alt} loading="lazy" className="size-full object-cover" />
      )}
    </div>
  )
}
