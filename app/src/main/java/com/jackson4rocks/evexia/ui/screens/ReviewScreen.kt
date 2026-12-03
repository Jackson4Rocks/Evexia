package com.jackson4rocks.evexia.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jackson4rocks.evexia.data.FlashcardEntity
import com.jackson4rocks.evexia.ui.AppUiState
import com.jackson4rocks.evexia.ui.components.BottomContentPadding
import com.jackson4rocks.evexia.ui.components.EmptyState
import com.jackson4rocks.evexia.ui.components.GlassSurface
import com.jackson4rocks.evexia.ui.components.PrimaryButton
import com.jackson4rocks.evexia.ui.components.ScreenHeader
import com.jackson4rocks.evexia.ui.components.SecondaryButton
import com.jackson4rocks.evexia.ui.theme.DF
import com.jackson4rocks.evexia.util.ReviewRating
import com.jackson4rocks.evexia.util.afterReview

@Composable
fun ReviewScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onReview: (Long, ReviewRating) -> Unit,
) {
    val due = remember(state.flashcards) {
        val now = System.currentTimeMillis()
        state.flashcards
            .filter { it.nextReviewAt == null || it.nextReviewAt <= now }
            .sortedWith(compareBy<FlashcardEntity>({ it.nextReviewAt ?: Long.MIN_VALUE }, { it.id }))
    }
    val initialCount = remember { due.size }
    val colors = DF.colors
    val type = DF.type
    var answerVisible by rememberSaveable { mutableStateOf(false) }
    var reviewedCount by rememberSaveable { mutableIntStateOf(0) }
    val current = due.firstOrNull()
    val currentSet = current?.let { card -> state.flashcardSets.firstOrNull { it.id == card.setId } }
    val currentSubject = currentSet?.let { set -> state.subject(set.subjectId) }

    Column(Modifier.fillMaxSize().padding(bottom = BottomContentPadding)) {
        ScreenHeader(
            title = "Study review",
            onBack = onBack,
            eyebrow = currentSubject?.name ?: "Spaced repetition",
        )
        if (current == null) {
            EmptyState(
                icon = Icons.Outlined.MenuBook,
                title = "You're up to date",
                message = if (reviewedCount > 0) {
                    "You reviewed $reviewedCount ${if (reviewedCount == 1) "card" else "cards"}. Your next cards will appear when they're due."
                } else {
                    "No cards are due right now. New flashcards will join your review queue automatically."
                },
                actionLabel = "Back to Home",
                onAction = onBack,
            )
        } else {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BasicText(
                    text = "${reviewedCount + 1} of ${initialCount.coerceAtLeast(reviewedCount + 1)} due",
                    style = type.caption.copy(color = colors.textSecondary),
                )
                Spacer(Modifier.height(10.dp))
                GlassSurface(
                    modifier = Modifier.fillMaxWidth().height(360.dp),
                    shape = RoundedCornerShape(28.dp),
                    strong = true,
                    contentPadding = PaddingValues(24.dp),
                    onClick = { answerVisible = !answerVisible },
                ) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        BasicText(
                            text = if (answerVisible) "ANSWER" else "QUESTION",
                            style = type.label.copy(color = colors.accentInk, letterSpacing = 1.2.sp),
                        )
                        Spacer(Modifier.height(18.dp))
                        BasicText(
                            text = if (answerVisible) current.answer.ifBlank { "No answer written yet." } else current.question,
                            style = type.serif.copy(
                                color = colors.textPrimary,
                                fontSize = 25.sp,
                                lineHeight = 32.sp,
                                textAlign = TextAlign.Center,
                            ),
                        )
                        Spacer(Modifier.height(20.dp))
                        BasicText(
                            text = if (answerVisible) "Tap to hide answer" else "Tap to reveal answer",
                            style = type.caption.copy(color = colors.textTertiary),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                BasicText(
                    text = currentSet?.title.orEmpty(),
                    style = type.caption.copy(color = colors.textSecondary, fontWeight = FontWeight.Medium),
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    RatingButton("Again", intervalLabel(current, ReviewRating.AGAIN), enabled = answerVisible, onClick = {
                        onReview(current.id, ReviewRating.AGAIN)
                        answerVisible = false
                        reviewedCount++
                    }, modifier = Modifier.weight(1f))
                    RatingButton("Hard", intervalLabel(current, ReviewRating.HARD), enabled = answerVisible, onClick = {
                        onReview(current.id, ReviewRating.HARD)
                        answerVisible = false
                        reviewedCount++
                    }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(9.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    RatingButton("Good", intervalLabel(current, ReviewRating.GOOD), enabled = answerVisible, onClick = {
                        onReview(current.id, ReviewRating.GOOD)
                        answerVisible = false
                        reviewedCount++
                    }, modifier = Modifier.weight(1f))
                    RatingButton("Easy", intervalLabel(current, ReviewRating.EASY), enabled = answerVisible, onClick = {
                        onReview(current.id, ReviewRating.EASY)
                        answerVisible = false
                        reviewedCount++
                    }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                BasicText(
                    text = "Your answers schedule future reviews. Everything stays on this device.",
                    style = type.caption.copy(color = colors.textTertiary, textAlign = TextAlign.Center),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}

private fun intervalLabel(card: FlashcardEntity, rating: ReviewRating): String {
    val now = System.currentTimeMillis()
    val nextReviewAt = card.afterReview(rating, now).nextReviewAt ?: return "Soon"
    val delta = nextReviewAt - now
    if (delta < 60 * 60 * 1000L) return "${(delta / (60 * 1000)).coerceAtLeast(1)} min"
    val days = (delta + 24 * 60 * 60 * 1000L - 1) / (24 * 60 * 60 * 1000L)
    return "$days ${if (days == 1L) "day" else "days"}"
}

@Composable
private fun RatingButton(
    title: String,
    interval: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        PrimaryButton(
            label = title,
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
        )
        BasicText(
            text = interval,
            style = DF.type.caption.copy(
                color = DF.colors.textTertiary,
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
            ),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
    }
}
