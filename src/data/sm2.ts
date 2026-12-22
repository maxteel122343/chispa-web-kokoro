/**
 * Exact TypeScript port of Chispa's Sm2Algorithm.kt (from FreeLingo flashcard_sm2.py).
 * Quality ratings: 1 = Again, 3 = Hard, 4 = Good, 5 = Easy.
 */
export interface Sm2Result {
  interval: number
  repetitions: number
  easeFactor: number
  nextReviewEpochDay: number
}

export function todayUtcEpochDay(): number {
  return Math.floor(Date.now() / 86_400_000)
}

export function updateSm2(
  quality: number,
  repetitions: number,
  interval: number,
  easeFactor: number,
  todayEpochDay: number,
): Sm2Result {
  const q = Math.max(0, Math.min(5, Math.round(quality)))
  let newRepetitions: number
  let newInterval: number

  if (q < 3) {
    newRepetitions = 0
    newInterval = 1
  } else {
    if (repetitions === 0) {
      newInterval = 1
    } else if (repetitions === 1) {
      newInterval = 6
    } else {
      newInterval = Math.max(1, Math.round(interval * easeFactor))
    }
    newRepetitions = repetitions + 1
  }

  const delta = 0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)
  const newEase = Math.max(1.3, easeFactor + delta)

  return {
    interval: newInterval,
    repetitions: newRepetitions,
    easeFactor: newEase,
    nextReviewEpochDay: todayEpochDay + newInterval,
  }
}

export function previewIntervalLabel(
  quality: number,
  repetitions: number,
  interval: number,
  easeFactor: number,
): string {
  const result = updateSm2(quality, repetitions, interval, easeFactor, 0)
  if (result.interval <= 1) return '1d'
  if (result.interval < 30) return `${result.interval}d`
  return `${Math.floor(result.interval / 30)}mo`
}
