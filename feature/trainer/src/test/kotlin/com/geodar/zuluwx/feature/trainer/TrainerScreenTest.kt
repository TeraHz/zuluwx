package com.geodar.zuluwx.feature.trainer

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.geodar.zuluwx.core.parser.study.ReviewGrade
import com.geodar.zuluwx.core.parser.study.StudyEngine
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h915dp")
class TrainerScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun singleCardFlashcardRevealsAndGrades_andExamDrillExplainsAnswer() {
        val reviewed = mutableListOf<Pair<String, ReviewGrade>>()

        composeRule.setContent {
            MaterialTheme {
                TrainerScreen(
                    masteryMap = emptyMap(),
                    onReviewFlashcard = { id, grade -> reviewed += id to grade },
                    nowEpochMs = 1_765_000_000_000L,
                )
            }
        }

        // Flashcard starts clean with question only -> Reveal Answer -> rate Good
        composeRule.onNodeWithText("Reveal Answer").performClick()
        composeRule.onNodeWithText("Good").performClick()
        assertThat(reviewed).hasSize(1)
        assertThat(reviewed.first().second).isEqualTo(ReviewGrade.GOOD)

        // Switch to Exam Drills -> pick the correct answer on question 1 -> reveals explanation
        composeRule.onNodeWithText("Exam Drills").performClick()
        val firstQ = StudyEngine.examQuestions.first()
        composeRule.onNodeWithText(firstQ.choices[firstQ.correctIndex]).performClick()
        composeRule.onNodeWithText("FEW and SCT", substring = true).assertIsDisplayed()
    }
}
