'use client'

import { useRef, useState } from 'react'
import { Dialog } from '@base-ui/react/dialog'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { ProductPhoto } from './ProductPhoto'
import { ApiError } from '@/lib/api/client'
import { compressImage } from '@/lib/imageCompress'
import { createOwnProduct, deleteOwnProductPhoto, updateOwnProduct, uploadOwnProductPhoto } from '@/lib/api/ownProductApi'
import { updateProductPointPolicy } from '@/lib/api/pointApi'
import { PRODUCT_POINT_POLICIES, parseRate, type ProductPointPolicy } from '@/types/point'
import {
  OWN_PRODUCT_CATEGORIES,
  OWN_PRODUCT_MAX,
  OWN_PRODUCT_PHOTO,
  type OwnProduct,
  type OwnProductCategory,
  type OwnProductInput,
} from '@/types/ownProduct'

const SELECT_CLASS = 'h-8 w-full rounded-md border border-gray-200 bg-white px-2 text-sm'

function initial(product: OwnProduct | null): OwnProductInput {
  if (!product) {
    return { code: '', name: '', category: 'FUNERAL_WREATH', spec: '', salePrice: null, cost: null, memo: '' }
  }
  return {
    code: product.code ?? '',
    name: product.name,
    category: product.category,
    spec: product.spec ?? '',
    salePrice: product.salePrice,
    cost: product.cost,
    memo: product.memo ?? '',
  }
}

/** 숫자만 남겨 금액으로. 비우면 null */
function toPrice(v: string): number | null {
  const d = v.replace(/\D/g, '')
  return d === '' ? null : Number(d)
}

function priceText(v: number | null): string {
  return v === null ? '' : v.toLocaleString('ko-KR')
}

/** 입력 오류 문구(없으면 null). 서버도 같은 규칙으로 다시 검사한다 */
function validate(f: OwnProductInput): string | null {
  if (!f.name.trim() || f.name.trim().length > OWN_PRODUCT_MAX.name) return '상품명을 1~100자로 입력해 주세요.'
  if (f.code.trim().length > OWN_PRODUCT_MAX.code) return '상품코드는 30자까지예요.'
  if (f.spec.trim().length > OWN_PRODUCT_MAX.spec) return '규격은 50자까지예요.'
  if (f.memo.trim().length > OWN_PRODUCT_MAX.memo) return '메모는 500자까지예요.'
  if (f.salePrice === null) return '판매가를 입력해 주세요.'
  if (f.salePrice > OWN_PRODUCT_MAX.price || (f.cost !== null && f.cost > OWN_PRODUCT_MAX.price)) {
    return '금액은 1억원까지예요.'
  }
  return null
}

interface Props {
  brandId: number
  /** null 이면 등록, 있으면 그 상품 수정 */
  product: OwnProduct | null
  onClose: () => void
  onSaved: (saved: OwnProduct) => void
  /** 사진은 바로 저장된다 — 창은 그대로 두고 목록만 새로 */
  onPhotoChanged: (saved: OwnProduct) => void
}

const TOO_LARGE = '사진이 너무 커요. 더 작은 사진을 골라 주세요.'

function photoError(e: unknown): string {
  if (e instanceof ApiError && e.status === 413) return TOO_LARGE
  if (e instanceof ApiError && e.code === 'SHOP_PRODUCT_005') return '사진을 읽지 못했어요. 다른 jpg·png 사진을 골라 주세요.'
  if (e instanceof ApiError && e.code === 'SHOP_PRODUCT_006') return '사진 저장소가 아직 준비되지 않았어요. 잠시 후 다시 시도해 주세요.'
  return e instanceof Error ? e.message : '사진을 저장하지 못했습니다.'
}

/** 자체 상품 등록·수정(#1099). 열 때마다 새로 마운트해 초기값을 잡는다(부모가 key 로). */
export function OwnProductDialog({ brandId, product, onClose, onSaved, onPhotoChanged }: Props) {
  const creating = product === null
  const [form, setForm] = useState<OwnProductInput>(() => initial(product))
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)
  const [photoUrl, setPhotoUrl] = useState<string | null>(product?.photoUrl ?? null)
  const [photoBusy, setPhotoBusy] = useState(false)
  const [photoStep, setPhotoStep] = useState<'shrink' | 'save'>('save')
  const [photoMessage, setPhotoMessage] = useState('')
  const fileRef = useRef<HTMLInputElement>(null)
  /** 적립 정책(#1207) */
  const [policy, setPolicy] = useState<ProductPointPolicy>(product?.pointPolicy ?? 'CUSTOMER_RATE')
  const [rateInput, setRateInput] = useState(product?.pointRate == null ? '' : String(product.pointRate))

  async function pickPhoto(file: File | undefined) {
    if (!file || product === null || photoBusy) return
    if (!(OWN_PRODUCT_PHOTO.types as readonly string[]).includes(file.type) || file.size > OWN_PRODUCT_PHOTO.maxBytes) {
      setPhotoMessage('사진은 30MB 이하 jpg·png 파일만 올릴 수 있어요.')
      return
    }
    setPhotoBusy(true)
    setPhotoStep('shrink')
    setPhotoMessage('')
    try {
      // 화면 요청은 Vercel 프록시(4.5MB 상한)를 거치므로 줄여서 보낸다. 줄이지 못하면 원본 그대로(아래 크기 검사)
      const upload = await compressImage(file)
      if (upload.size > OWN_PRODUCT_PHOTO.uploadMaxBytes) {
        setPhotoMessage(TOO_LARGE)
        return
      }
      setPhotoStep('save')
      const saved = await uploadOwnProductPhoto(brandId, product.id, upload)
      setPhotoUrl(saved.photoUrl)
      onPhotoChanged(saved)
    } catch (e) {
      setPhotoMessage(photoError(e))
    } finally {
      setPhotoBusy(false)
    }
  }

  async function removePhoto() {
    if (product === null || photoBusy || !window.confirm('대표 사진을 지울까요?')) return
    setPhotoStep('save')
    setPhotoBusy(true)
    setPhotoMessage('')
    try {
      const saved = await deleteOwnProductPhoto(brandId, product.id)
      setPhotoUrl(saved.photoUrl)
      onPhotoChanged(saved)
    } catch (e) {
      setPhotoMessage(photoError(e))
    } finally {
      setPhotoBusy(false)
    }
  }

  function set<K extends keyof OwnProductInput>(key: K, value: OwnProductInput[K]) {
    setForm((f) => ({ ...f, [key]: value }))
    setError('')
  }

  async function submit() {
    if (saving) return
    const problem = validate(form)
    if (problem) {
      setError(problem)
      return
    }
    const rate = policy === 'PRODUCT_RATE' ? parseRate(rateInput) : null
    if (policy === 'PRODUCT_RATE' && (rate === undefined || rate === null)) {
      setError('상품 적립률을 0~100 사이, 소수 둘째 자리까지 입력해 주세요.')
      return
    }
    setSaving(true)
    setError('')
    try {
      let saved = creating ? await createOwnProduct(brandId, form) : await updateOwnProduct(brandId, product.id, form)
      if (policy !== saved.pointPolicy || (rate ?? null) !== saved.pointRate) {
        try {
          const p = await updateProductPointPolicy(brandId, saved.id, policy, rate ?? null)
          saved = { ...saved, pointPolicy: p.pointPolicy, pointRate: p.pointRate }
        } catch (e) {
          window.alert(`상품은 저장했지만 적립 정책을 저장하지 못했어요.\n${e instanceof Error ? e.message : ''}`)
        }
      }
      onSaved(saved)
    } catch (e) {
      if (e instanceof ApiError && e.code === 'SHOP_PRODUCT_003') {
        setError('이미 쓰고 있는 상품코드예요. 다른 코드를 넣거나 비워 두세요.')
      } else {
        setError(e instanceof Error ? e.message : '저장하지 못했습니다.')
      }
    } finally {
      setSaving(false)
    }
  }

  return (
    <Dialog.Root open onOpenChange={(next) => { if (!next) onClose() }}>
      <Dialog.Portal>
        <Dialog.Backdrop className="fixed inset-0 z-[60] bg-black/30" />
        <Dialog.Popup className="fixed inset-0 z-[60] flex flex-col bg-white shadow-xl sm:inset-auto sm:top-1/2 sm:left-1/2 sm:max-h-[92vh] sm:w-[calc(100%-2rem)] sm:max-w-lg sm:-translate-x-1/2 sm:-translate-y-1/2 sm:rounded-lg">
          <div className="border-b border-gray-100 px-4 py-3">
            <Dialog.Title className="text-base font-semibold">{creating ? '자체 상품 등록' : `자체 상품 수정 · ${product.name}`}</Dialog.Title>
            <Dialog.Description className="text-xs text-gray-400">
              주문에는 접수할 때의 상품명·규격·단가가 남아요. 바꿔도 지난 주문은 그대로예요.
            </Dialog.Description>
          </div>

          <div className="min-h-0 flex-1 space-y-3 overflow-y-auto px-4 py-3 text-sm">
            <div className="space-y-1">
              <span className="text-xs font-medium text-gray-600">대표 사진</span>
              {creating ? (
                <p className="text-xs text-gray-400">상품을 등록한 뒤 [수정]에서 사진을 올릴 수 있어요.</p>
              ) : (
                <div className="flex items-center gap-3">
                  <div className="relative">
                    <ProductPhoto url={photoUrl} alt={`${product.name} 사진`} className="size-20 rounded-md" />
                    {!photoUrl && <span className="absolute inset-0 flex items-center justify-center text-xs text-gray-400">사진 없음</span>}
                  </div>
                  <div className="space-y-1">
                    <input ref={fileRef} type="file" accept="image/jpeg,image/png" className="hidden" aria-label="사진 파일"
                      onChange={(e) => { void pickPhoto(e.target.files?.[0]); e.target.value = '' }} />
                    <div className="flex gap-1">
                      <Button size="sm" variant="outline" disabled={photoBusy} onClick={() => fileRef.current?.click()}>
                        {photoBusy ? (photoStep === 'shrink' ? '사진 줄이는 중…' : '저장 중…') : photoUrl ? '사진 바꾸기' : '사진 올리기'}
                      </Button>
                      {photoUrl && (
                        <Button size="sm" variant="outline" disabled={photoBusy} onClick={removePhoto}>지우기</Button>
                      )}
                    </div>
                    <p className="text-xs text-gray-400">jpg·png 30MB까지 · 고르면 줄여서 바로 저장돼요</p>
                  </div>
                </div>
              )}
              {photoMessage && <p className="text-xs text-red-600">{photoMessage}</p>}
            </div>
            <label className="block space-y-1">
              <span className="text-xs font-medium text-gray-600">상품명*</span>
              <Input aria-label="상품명" value={form.name} onChange={(e) => set('name', e.target.value)} />
            </label>
            <div className="grid gap-3 sm:grid-cols-2">
              <label className="block space-y-1">
                <span className="text-xs font-medium text-gray-600">카테고리*</span>
                <select aria-label="카테고리" className={SELECT_CLASS} value={form.category}
                  onChange={(e) => set('category', e.target.value as OwnProductCategory)}>
                  {OWN_PRODUCT_CATEGORIES.map((c) => <option key={c.value} value={c.value}>{c.label}</option>)}
                </select>
              </label>
              <label className="block space-y-1">
                <span className="text-xs font-medium text-gray-600">규격</span>
                <Input aria-label="규격" placeholder="대·특대·3단 등" value={form.spec} onChange={(e) => set('spec', e.target.value)} />
              </label>
              <label className="block space-y-1">
                <span className="text-xs font-medium text-gray-600">판매가*</span>
                <Input aria-label="판매가" inputMode="numeric" placeholder="0" value={priceText(form.salePrice)}
                  onChange={(e) => set('salePrice', toPrice(e.target.value))} />
              </label>
              <label className="block space-y-1">
                <span className="text-xs font-medium text-gray-600">원가</span>
                <Input aria-label="원가" inputMode="numeric" placeholder="선택" value={priceText(form.cost)}
                  onChange={(e) => set('cost', toPrice(e.target.value))} />
              </label>
              <label className="block space-y-1 sm:col-span-2">
                <span className="text-xs font-medium text-gray-600">상품코드</span>
                <Input aria-label="상품코드" placeholder="선택 · 브랜드 안에서 겹치지 않게" value={form.code}
                  onChange={(e) => set('code', e.target.value)} />
              </label>
              <div className="space-y-1 sm:col-span-2">
                <span className="text-xs font-medium text-gray-600">포인트 적립</span>
                <div className="flex items-center gap-2">
                  <select aria-label="적립 정책" className={`${SELECT_CLASS} sm:w-56`} value={policy}
                    onChange={(e) => { setPolicy(e.target.value as ProductPointPolicy); setError('') }}>
                    {PRODUCT_POINT_POLICIES.map((p) => <option key={p.value} value={p.value}>{p.label}</option>)}
                  </select>
                  {policy === 'PRODUCT_RATE' && (
                    <span className="flex items-center gap-1">
                      <Input aria-label="상품 적립률" inputMode="decimal" placeholder="0" className="w-20" value={rateInput}
                        onChange={(e) => { setRateInput(e.target.value.replace(/[^\d.]/g, '')); setError('') }} />
                      <span className="text-xs text-gray-500">%</span>
                    </span>
                  )}
                </div>
                <p className="text-xs text-gray-400">
                  {policy === 'EXCLUDED'
                    ? '이 상품은 포인트를 적립하지 않아요.'
                    : policy === 'PRODUCT_RATE'
                      ? '고객 기본 적립률보다 이 비율을 먼저 써요. 0%도 그대로 0%예요.'
                      : '주문 고객의 기본 적립률로 적립해요.'}{' '}
                  바꿔도 이미 적립된 주문은 그대로예요.
                </p>
              </div>
              <label className="block space-y-1 sm:col-span-2">
                <span className="text-xs font-medium text-gray-600">메모</span>
                <textarea aria-label="메모" rows={3} className="w-full rounded-md border border-gray-200 px-2 py-1.5 text-sm"
                  value={form.memo} onChange={(e) => set('memo', e.target.value)} />
              </label>
            </div>
            {error && <p className="text-sm text-red-600">{error}</p>}
          </div>

          <div className="flex justify-end gap-2 border-t border-gray-100 px-4 py-3">
            <Button size="sm" variant="outline" onClick={onClose}>닫기</Button>
            <Button size="sm" disabled={saving} onClick={submit}>
              {saving ? '저장 중…' : creating ? '등록' : '저장'}
            </Button>
          </div>
        </Dialog.Popup>
      </Dialog.Portal>
    </Dialog.Root>
  )
}
