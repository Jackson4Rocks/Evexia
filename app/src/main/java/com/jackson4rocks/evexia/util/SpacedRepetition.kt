package com.jackson4rocks.evexia.util

import com.jackson4rocks.evexia.data.FlashcardEntity
import kotlin.math.ceil

enum class ReviewRating {
    AGAIN,
    HARD,
    GOOD,
    EASY,
}

fun FlashcardEntity.afterReview(rating: ReviewRating, now: Long): FlashcardEntity {
    val nextRepetitions: Int
    val nextInterval: Int
    val nextEase: Double
    val nextDue: Long

    when (rating) {
        ReviewRating.AGAIN -> {
            nextRepetitions = 0
            nextInterval = 0
            nextEase = (easeFactor - 0.2).coerceAtLeast(MIN_EASE)
            nextDue = now + AGAIN_DELAY_MS
        }
        ReviewRating.HARD -> {
            nextRepetitions = repetitions + 1
            nextInterval = when (repetitions) {
                0 -> 1
                1 -> 2
                else -> ceil(intervalDays.coerceAtLeast(1) * 1.2).toInt()
            }
            nextEase = (easeFactor - 0.15).coerceAtLeast(MIN_EASE)
            nextDue = now + nextInterval * DAY_MS
        }
        ReviewRating.GOOD -> {
            nextRepetitions = repetitions + 1
            nextInterval = when (repetitions) {
                0 -> 1
                1 -> 3
                else -> ceil(intervalDays.coerceAtLeast(1) * easeFactor).toInt()
            }
            nextEase = easeFactor.coerceAtLeast(MIN_EASE)
            nextDue = now + nextInterval * DAY_MS
        }
        ReviewRating.EASY -> {
            nextRepetitions = repetitions + 1
            nextInterval = when (repetitions) {
                0 -> 4
                else -> ceil(intervalDays.coerceAtLeast(1) * easeFactor * 1.3).toInt()
            }
            nextEase = easeFactor + 0.15
            nextDue = now + nextInterval * DAY_MS
        }
    }

    return copy(
        nextReviewAt = nextDue,
        intervalDays = nextInterval,
        easeFactor = nextEase,
        repetitions = nextRepetitions,
        lastReviewedAt = now,
    )
}

private const val MIN_EASE = 1.3
private const val DAY_MS = 24 * 60 * 60 * 1000L
private const val AGAIN_DELAY_MS = 10 * 60 * 1000L
