// 개인정보처리방침·이용약관·푸터에 쓰는 사업자 정보. 카카오 비즈니스 정보와 같아야 한다.
export const BUSINESS = {
  companyName: '바우림',
  ceoName: '김정인',
  businessNumber: '750-44-01239',
  mailOrderNumber: '제2026-서울강남-03243호',
  address: '서울특별시 강남구 자곡로11길 28',
  contactEmail: 'arneg0shua@gmail.com',
  contactPhone: '',
} as const

export const PRIVACY_OFFICER = {
  name: '김정인',
  position: '대표',
  email: 'arneg0shua@gmail.com',
  phone: '',
} as const

// 문구를 바꾸면 버전과 시행일을 올리고, 이전 버전은 처리방침의 변경 이력에 남긴다.
// 카카오 로그인 가입 동의 기록에 이 버전을 함께 저장한다.
export const PRIVACY_VERSION = 'v1'
export const PRIVACY_EFFECTIVE_DATE = '2026-12-08'
export const TERMS_VERSION = 'v1'
export const TERMS_EFFECTIVE_DATE = '2026-12-08'
