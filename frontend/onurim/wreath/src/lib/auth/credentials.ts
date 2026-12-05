export const LOGIN_ID_RULE = '영문·숫자 4~20자'
export const PASSWORD_RULE = '8자 이상, 영문과 숫자 포함'

export function isValidLoginId(value: string): boolean {
  return /^[A-Za-z0-9]{4,20}$/.test(value)
}

export function isValidPassword(value: string): boolean {
  return value.length >= 8 && value.length <= 64 && /[A-Za-z]/.test(value) && /\d/.test(value)
}
