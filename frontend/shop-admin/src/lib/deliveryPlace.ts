/**
 * '배송지' 한 칸(#1192). 직원 접수는 배송지를 주소 칸에만 저장하고, 예전 주문·AI flower 주문은 장소명·주소가 따로 있어
 * 이어 붙인다(한쪽이 다른 쪽을 포함하면 긴 쪽 하나). 서버 ShopOrderDetails.deliveryPlace() 와 같은 규칙.
 */
export function deliveryPlace(placeName: string | null | undefined, address: string | null | undefined): string {
  const place = (placeName ?? '').trim()
  const addr = (address ?? '').trim()
  if (!place) return addr
  if (!addr) return place
  if (addr.includes(place)) return addr
  if (place.includes(addr)) return place
  return `${place} ${addr}`
}
