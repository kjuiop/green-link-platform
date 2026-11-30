export const POINT_RATE = 0.01

export function calcPoints(amount: number): number {
  return Math.floor(amount * POINT_RATE)
}
