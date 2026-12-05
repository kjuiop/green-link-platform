/** Claude 가 이미지를 읽는 데 충분한 긴 변 길이. 그 이상은 서버에서 다시 줄이므로 보내지 않는다. */
const MAX_SIDE = 1568
const JPEG_QUALITY = 0.85
/** 원본 파일 상한(디코드 전). 휴대폰 캡처는 보통 수 MB 이하다. */
const MAX_FILE_BYTES = 20 * 1024 * 1024

export class ImageUnreadableError extends Error {}

/**
 * 캡처 이미지를 긴 변 1568px JPEG 로 줄여 순수 base64(접두사 없음)로 돌려준다.
 * 브라우저가 열지 못하는 형식(HEIC 등)·너무 큰 파일은 ImageUnreadableError.
 */
export async function shrinkImage(file: File): Promise<string> {
  if (!file.type.startsWith('image/') || file.size > MAX_FILE_BYTES) throw new ImageUnreadableError()
  let bitmap: ImageBitmap
  try {
    bitmap = await createImageBitmap(file)
  } catch {
    throw new ImageUnreadableError()
  }
  try {
    const scale = Math.min(1, MAX_SIDE / Math.max(bitmap.width, bitmap.height))
    const width = Math.max(1, Math.round(bitmap.width * scale))
    const height = Math.max(1, Math.round(bitmap.height * scale))
    const canvas = document.createElement('canvas')
    canvas.width = width
    canvas.height = height
    const context = canvas.getContext('2d')
    if (!context) throw new ImageUnreadableError()
    // 투명 PNG 가 검게 나오지 않도록 흰 바탕을 깐다
    context.fillStyle = '#fff'
    context.fillRect(0, 0, width, height)
    context.drawImage(bitmap, 0, 0, width, height)
    const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, 'image/jpeg', JPEG_QUALITY))
    if (!blob) throw new ImageUnreadableError()
    return await toBase64(blob)
  } finally {
    bitmap.close()
  }
}

function toBase64(blob: Blob): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => {
      const url = String(reader.result)
      resolve(url.slice(url.indexOf(',') + 1))
    }
    reader.onerror = () => reject(new ImageUnreadableError())
    reader.readAsDataURL(blob)
  })
}
