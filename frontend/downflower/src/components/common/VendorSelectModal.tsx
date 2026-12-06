'use client'

import { useEffect, useMemo, useState } from 'react'
import { AlertTriangle, ArrowLeft, X } from 'lucide-react'
import { SIDO_LIST } from '@/data/regions'
import { PRODUCT_CATEGORIES, categoryLabel, type ProductCategory } from '@/lib/constants/productCategory'
import { PRODUCT_SIZES, UNCLASSIFIED, usesSize } from '@/lib/constants/productSize'
import { PRICE_BANDS, PRICE_CEILINGS, ceilingLabel, usesCeiling, usesPriceBand } from '@/lib/constants/priceBand'
import { fetchAllProducts, fetchSellableVendorProducts, searchVendorsByProduct } from '@/lib/api/productApi'
import { fetchVendorRecentPhotos, type VendorRecentPhoto } from '@/lib/api/vendorApi'
import { fetchActiveRegionGuides, type RegionGuide } from '@/lib/api/regionGuideApi'
import RegionGuidePopup from '@/components/common/RegionGuidePopup'
import { formatRegions } from '@/lib/utils/formatRegions'
import type { Product, VendorProduct, VendorSearchParams, VendorSearchResult } from '@/types/product'

type Props = {
  open: boolean
  onSelect: (vendor: VendorSearchResult, product: VendorProduct) => void
  onClose: () => void
}

type SearchState = { key: string; vendors: VendorSearchResult[]; error: string }
type DetailState = { vendorId: string; products: VendorProduct[]; photos: VendorRecentPhoto[] }

const selectClass =
  'h-8 w-full rounded border border-gray-200 bg-white px-2 text-xs focus:outline-none focus:ring-1 focus:ring-green-700 disabled:bg-gray-50 disabled:text-gray-400'

export default function VendorSelectModal({ open, onSelect, onClose }: Props) {
  if (!open) return null
  return <VendorSelectModalBody onSelect={onSelect} onClose={onClose} />
}

function VendorSelectModalBody({ onSelect, onClose }: Omit<Props, 'open'>) {
  const [category, setCategory] = useState<ProductCategory | ''>('')
  // 카테고리별 분류 값: 가격대(PriceBand) / 관엽 크기(ProductSize·UNCLASSIFIED) / 분재 가격 상한(원). 비면 전체
  const [classValue, setClassValue] = useState('')
  const [sido, setSido] = useState('')
  const [sigungu, setSigungu] = useState('')

  const [baseProducts, setBaseProducts] = useState<Product[]>([])
  const [search, setSearch] = useState<SearchState | null>(null)
  const [selectedVendor, setSelectedVendor] = useState<VendorSearchResult | null>(null)
  const [detail, setDetail] = useState<DetailState | null>(null)
  const [showAllProducts, setShowAllProducts] = useState(false)
  const [expandedPhoto, setExpandedPhoto] = useState<string | null>(null)
  const [regionGuides, setRegionGuides] = useState<RegionGuide[]>([])
  const [guideOpen, setGuideOpen] = useState(false)

  const filterKind = !category ? null : usesSize(category) ? 'SIZE' : usesCeiling(category) ? 'CEILING' : usesPriceBand(category) ? 'BAND' : null
  const searchKey = JSON.stringify([category, classValue, sido, sigungu])
  const searchLoading = search?.key !== searchKey
  const detailLoading = selectedVendor !== null && detail?.vendorId !== selectedVendor.vendorId

  useEffect(() => {
    fetchAllProducts().then(setBaseProducts).catch(() => {})
    fetchActiveRegionGuides().then(setRegionGuides).catch(() => {})
  }, [])

  useEffect(() => {
    let cancelled = false
    const params: VendorSearchParams = {
      category: category || undefined,
      sizeClass: filterKind === 'SIZE' && classValue ? (classValue as VendorSearchParams['sizeClass']) : undefined,
      priceBand: filterKind === 'BAND' && classValue ? (classValue as VendorSearchParams['priceBand']) : undefined,
      priceCeiling: filterKind === 'CEILING' && classValue ? Number(classValue) : undefined,
      sido: sido || undefined,
      sigungu: sigungu || undefined,
    }
    searchVendorsByProduct(params)
      .then((vendors) => { if (!cancelled) setSearch({ key: searchKey, vendors, error: '' }) })
      .catch((e: Error) => { if (!cancelled) setSearch({ key: searchKey, vendors: [], error: e.message }) })
    return () => { cancelled = true }
  }, [searchKey, category, filterKind, classValue, sido, sigungu])

  const selectedVendorId = selectedVendor?.vendorId
  useEffect(() => {
    if (!selectedVendorId) return
    let cancelled = false
    Promise.all([
      fetchSellableVendorProducts(selectedVendorId).catch(() => [] as VendorProduct[]),
      fetchVendorRecentPhotos(selectedVendorId, 5),
    ]).then(([products, photos]) => {
      if (!cancelled) setDetail({ vendorId: selectedVendorId, products, photos })
    })
    return () => { cancelled = true }
  }, [selectedVendorId])

  // 미분류 관엽 기본상품이 있을 때만 "미분류" 항목을 보여 준다(분류 지정이 끝나면 사라짐)
  const hasUnclassified = useMemo(
    () => baseProducts.some((p) => usesSize(p.category) && !p.sizeClass),
    [baseProducts],
  )
  const sidoGuides = useMemo(() => regionGuides.filter((g) => g.sido === sido), [regionGuides, sido])
  const sigunguList = useMemo(() => SIDO_LIST.find((s) => s.name === sido)?.sigunguList ?? [], [sido])

  const handleCategoryChange = (value: string) => {
    setCategory(value as ProductCategory | '')
    setClassValue('')
  }

  const handleSidoChange = (value: string) => {
    setSido(value)
    setSigungu('')
  }

  const handleVendorClick = (vendor: VendorSearchResult) => {
    setSelectedVendor(vendor)
    setShowAllProducts(false)
  }

  // 오른쪽 상품: 카테고리 + 분류(분류 값은 서버가 발주 화면 가격 = 가격 + 수수료 기준으로 계산), 가격 낮은 순·기본상품 먼저
  const detailProducts = useMemo(() => {
    if (!detail) return []
    const matches = (p: VendorProduct) => {
      if (category && p.category !== category) return false
      if (!classValue || !filterKind) return true
      if (filterKind === 'SIZE') return classValue === UNCLASSIFIED ? !p.sizeClass : p.sizeClass === classValue
      if (filterKind === 'CEILING') return p.priceCeiling !== null && p.priceCeiling <= Number(classValue)
      return p.priceBand === classValue
    }
    const list = showAllProducts ? detail.products : detail.products.filter(matches)
    return [...list].sort((a, b) => a.price - b.price || Number(b.baseProductId !== null) - Number(a.baseProductId !== null))
  }, [detail, showAllProducts, category, filterKind, classValue])

  const vendors = search?.vendors ?? []
  const isClosed = selectedVendor?.businessStatus === 'CLOSED'

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-0 md:p-4" onClick={onClose}>
      <div
        className="flex h-full w-full max-w-5xl flex-col bg-white shadow-xl md:h-[85vh] md:rounded-lg"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between border-b px-4 py-3">
          <h2 className="text-base font-semibold">수주업체·상품 선택</h2>
          <button onClick={onClose} className="rounded p-1 hover:bg-gray-100">
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="space-y-2 border-b bg-gray-50 px-4 py-3">
          <div className="grid grid-cols-2 gap-2 sm:grid-cols-3">
            <select value={category} onChange={(e) => handleCategoryChange(e.target.value)} className={selectClass}>
              <option value="">카테고리 전체</option>
              {PRODUCT_CATEGORIES.map((c) => (
                <option key={c.value} value={c.value}>{c.label}</option>
              ))}
            </select>
            <select
              value={classValue}
              onChange={(e) => setClassValue(e.target.value)}
              disabled={!filterKind}
              aria-label="분류"
              className={selectClass}
            >
              {!filterKind && <option value="">카테고리를 먼저 선택</option>}
              {filterKind === 'BAND' && (
                <>
                  <option value="">가격대 전체</option>
                  {PRICE_BANDS.map((b) => (
                    <option key={b.value} value={b.value}>{b.label}</option>
                  ))}
                </>
              )}
              {filterKind === 'SIZE' && (
                <>
                  <option value="">크기 전체</option>
                  {PRODUCT_SIZES.map((sz) => (
                    <option key={sz.value} value={sz.value}>{sz.label} ({sz.spec})</option>
                  ))}
                  {hasUnclassified && <option value={UNCLASSIFIED}>미분류</option>}
                </>
              )}
              {filterKind === 'CEILING' && (
                <>
                  <option value="">가격 상한 전체</option>
                  {PRICE_CEILINGS.map((c) => (
                    <option key={c} value={c}>{ceilingLabel(c)}</option>
                  ))}
                </>
              )}
            </select>
          </div>
          <div className="grid grid-cols-2 gap-2 sm:grid-cols-3">
            <div className="flex gap-1.5">
              <select value={sido} onChange={(e) => handleSidoChange(e.target.value)} className={selectClass}>
                <option value="">시·도 전체</option>
                {SIDO_LIST.map((s) => (
                  <option key={s.name} value={s.name}>{s.name}</option>
                ))}
              </select>
              {sido && sidoGuides.length > 0 && (
                <button
                  onClick={() => setGuideOpen(true)}
                  className="flex h-8 shrink-0 items-center gap-1 rounded bg-red-600 px-2 text-xs font-medium text-white hover:bg-red-700"
                >
                  <AlertTriangle className="h-3.5 w-3.5" />
                  화환반입안내
                </button>
              )}
            </div>
            <select value={sigungu} onChange={(e) => setSigungu(e.target.value)} disabled={!sido} className={selectClass}>
              <option value="">시·군·구 전체</option>
              {sigunguList.map((sg) => (
                <option key={sg} value={sg}>{sg}</option>
              ))}
            </select>
          </div>
        </div>

        <div className="flex min-h-0 flex-1">
          <div className={`min-h-0 w-full flex-col border-r md:flex md:w-5/12 ${selectedVendor ? 'hidden' : 'flex'}`}>
            <p className="border-b px-4 py-2 text-xs text-gray-500">
              {searchLoading ? '검색 중...' : `${vendors.length}개 업체`}
            </p>
            <div className="flex-1 space-y-2 overflow-y-auto p-3">
              {search?.error && <p className="rounded bg-red-50 px-3 py-2 text-xs text-red-600">{search.error}</p>}
              {!searchLoading && vendors.length === 0 && !search?.error && (
                <p className="py-10 text-center text-sm text-gray-400">조건에 맞는 수주업체가 없습니다.</p>
              )}
              {vendors.map((v) => {
                const active = selectedVendor?.vendorId === v.vendorId
                return (
                  <button
                    key={v.vendorId}
                    onClick={() => handleVendorClick(v)}
                    className={`w-full rounded-lg border p-3 text-left transition-colors ${
                      active ? 'border-green-600 bg-green-50' : 'bg-white hover:border-green-500 hover:bg-green-50'
                    }`}
                  >
                    <div className="flex items-center gap-2">
                      <p className="text-sm font-medium">{v.companyName}</p>
                      {v.businessStatus === 'CLOSED' && (
                        <span className="rounded bg-gray-200 px-1.5 py-0.5 text-xs text-gray-500">휴무중</span>
                      )}
                    </div>
                    <p className="mt-1 text-xs text-gray-600">
                      최저 <span className="font-semibold text-green-700">{v.minPrice.toLocaleString()}원</span>
                      <span className="ml-2 text-gray-400">상품 {v.matchedProductCount}개</span>
                    </p>
                    {v.regions.length > 0 && (
                      <p className="mt-1 truncate text-xs text-gray-400">{formatRegions(v.regions)}</p>
                    )}
                  </button>
                )
              })}
            </div>
          </div>

          <div className={`min-h-0 w-full flex-col md:flex md:w-7/12 ${selectedVendor ? 'flex' : 'hidden'}`}>
            {!selectedVendor ? (
              <p className="m-auto text-sm text-gray-400">왼쪽에서 수주업체를 선택하세요.</p>
            ) : (
              <div className="flex-1 space-y-5 overflow-y-auto p-4">
                <button
                  onClick={() => setSelectedVendor(null)}
                  className="flex items-center gap-1 text-xs text-gray-500 hover:text-gray-800 md:hidden"
                >
                  <ArrowLeft className="h-3.5 w-3.5" /> 업체 목록
                </button>

                <div>
                  <div className="flex items-center gap-2">
                    <h3 className="text-base font-semibold">{selectedVendor.companyName}</h3>
                    {isClosed && <span className="rounded bg-gray-200 px-1.5 py-0.5 text-xs text-gray-500">휴무중</span>}
                  </div>
                  <dl className="mt-2 space-y-1 text-xs">
                    <div className="flex gap-2">
                      <dt className="w-16 shrink-0 text-gray-400">배송 가능</dt>
                      <dd className="text-gray-700">
                        {selectedVendor.regions.length > 0 ? formatRegions(selectedVendor.regions) : '-'}
                      </dd>
                    </div>
                    <div className="flex gap-2">
                      <dt className="w-16 shrink-0 text-gray-400">연락처</dt>
                      <dd className="text-gray-700">{selectedVendor.phone ?? '-'}</dd>
                    </div>
                  </dl>
                </div>

                <div>
                  <p className="mb-2 text-xs font-medium text-gray-500">최근 배송완료 사진</p>
                  {detailLoading ? (
                    <p className="text-xs text-gray-400">불러오는 중...</p>
                  ) : !detail || detail.photos.length === 0 ? (
                    <p className="text-xs text-gray-400">등록된 배송완료 사진이 없습니다.</p>
                  ) : (
                    <div className="flex flex-wrap gap-2">
                      {detail.photos.map((p) => (
                        <img
                          key={p.id}
                          src={p.photoUrl}
                          alt="배송완료 사진"
                          className="h-20 w-20 cursor-pointer rounded object-cover transition-opacity hover:opacity-80"
                          onClick={() => setExpandedPhoto(p.photoUrl)}
                        />
                      ))}
                    </div>
                  )}
                </div>

                <div>
                  <div className="mb-2 flex items-center justify-between">
                    <p className="text-xs font-medium text-gray-500">상품 목록</p>
                    <button
                      onClick={() => setShowAllProducts((v) => !v)}
                      className="text-xs text-blue-600 hover:underline"
                    >
                      {showAllProducts ? '조건에 맞는 상품만' : '전체 상품 보기'}
                    </button>
                  </div>
                  {detailLoading ? (
                    <p className="py-6 text-center text-xs text-gray-400">불러오는 중...</p>
                  ) : detailProducts.length === 0 ? (
                    <p className="py-6 text-center text-xs text-gray-400">표시할 상품이 없습니다.</p>
                  ) : (
                    <ul className="space-y-2">
                      {detailProducts.map((p) => (
                        <li key={p.id} className="flex items-center justify-between gap-3 rounded-lg border p-3">
                          <div className="min-w-0">
                            <div className="flex items-center gap-1.5">
                              <p className="truncate text-sm font-medium">{p.name}</p>
                              <span
                                className={`shrink-0 rounded px-1.5 py-0.5 text-[11px] ${
                                  p.baseProductId ? 'bg-green-50 text-green-700' : 'bg-blue-50 text-blue-700'
                                }`}
                              >
                                {p.baseProductId ? '본부 기본상품' : '수주사 자체상품'}
                              </span>
                            </div>
                            <p className="mt-0.5 text-xs text-gray-500">
                              {categoryLabel(p.category)}
                              {p.memo && <span className="ml-2 text-gray-400">{p.memo}</span>}
                            </p>
                            <p className="mt-0.5 text-sm font-semibold text-green-700">{p.price.toLocaleString()}원</p>
                          </div>
                          <button
                            disabled={isClosed}
                            onClick={() => onSelect(selectedVendor, p)}
                            className="shrink-0 rounded bg-green-700 px-3 py-1.5 text-xs text-white hover:bg-green-800 disabled:cursor-not-allowed disabled:bg-gray-300"
                          >
                            선택
                          </button>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
              </div>
            )}
          </div>
        </div>
      </div>

      {guideOpen && sido && sidoGuides.length > 0 && (
        <RegionGuidePopup sido={sido} guides={sidoGuides} onClose={() => setGuideOpen(false)} />
      )}

      {expandedPhoto && (
        <div
          className="fixed inset-0 z-[100] flex items-center justify-center bg-black/75"
          onClick={(e) => { e.stopPropagation(); setExpandedPhoto(null) }}
        >
          <img src={expandedPhoto} alt="배송완료 사진 확대" className="max-h-[90vh] max-w-[90vw] rounded shadow-xl" />
        </div>
      )}
    </div>
  )
}
