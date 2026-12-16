package com.geodar.zuluwx.feature.trainer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geodar.zuluwx.core.parser.study.ExamQuestion
import com.geodar.zuluwx.core.parser.study.FlashcardPrompt
import com.geodar.zuluwx.core.parser.study.MasteryCardState
import com.geodar.zuluwx.core.parser.study.ReviewGrade
import com.geodar.zuluwx.core.parser.study.StudyEngine

private enum class StudyMode(val label: String) {
    FLASHCARDS("Flashcards"),
    EXAM_DRILLS("Exam Drills"),
}

@Composable
fun TrainerScreen(
    masteryMap: Map<String, MasteryCardState>,
    onReviewFlashcard: (String, ReviewGrade) -> Unit,
    nowEpochMs: Long = System.currentTimeMillis(),
    modifier: Modifier = Modifier,
) {
    var modeIndex by rememberSaveable { mutableIntStateOf(0) }
    val mode = StudyMode.entries[modeIndex]

    val deck = remember(masteryMap, nowEpochMs) {
        StudyEngine.selectDueFlashcards(masteryMap, nowEpochMs, limit = StudyEngine.flashcards.size)
    }
    var cardCursor by rememberSaveable { mutableIntStateOf(0) }
    var isAnswerRevealed by rememberSaveable { mutableStateOf(false) }

    val questions = StudyEngine.examQuestions
    var questionCursor by rememberSaveable { mutableIntStateOf(0) }
    var selectedChoice by rememberSaveable { mutableIntStateOf(-1) }

    val masteredCount = remember(masteryMap) {
        masteryMap.values.count { it.repetitions >= 2 }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Study & Practice",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "$masteredCount/${StudyEngine.flashcards.size} mastered",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            StudyMode.entries.forEachIndexed { idx, item ->
                SegmentedButton(
                    selected = modeIndex == idx,
                    onClick = { modeIndex = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = StudyMode.entries.size),
                ) {
                    Text(item.label)
                }
            }
        }

        when (mode) {
            StudyMode.FLASHCARDS -> {
                val activeCard = deck[cardCursor % deck.size]
                SingleFlashcardView(
                    card = activeCard,
                    revealed = isAnswerRevealed,
                    onReveal = { isAnswerRevealed = true },
                    onGrade = { grade ->
                        onReviewFlashcard(activeCard.tokenId, grade)
                        isAnswerRevealed = false
                        cardCursor = (cardCursor + 1) % deck.size
                    },
                )
            }

            StudyMode.EXAM_DRILLS -> {
                val activeQuestion = questions[questionCursor % questions.size]
                SingleExamDrillView(
                    question = activeQuestion,
                    questionNumber = (questionCursor % questions.size) + 1,
                    totalQuestions = questions.size,
                    selectedChoice = selectedChoice,
                    onSelectChoice = { idx ->
                        if (selectedChoice == -1) selectedChoice = idx
                    },
                    onNextQuestion = {
                        selectedChoice = -1
                        questionCursor = (questionCursor + 1) % questions.size
                    },
                )
            }
        }
    }
}

@Composable
private fun SingleFlashcardView(
    card: FlashcardPrompt,
    revealed: Boolean,
    onReveal: () -> Unit,
    onGrade: (ReviewGrade) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = card.category,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    text = card.codeExample,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }

            Text(
                text = card.question,
                style = MaterialTheme.typography.titleMedium,
            )

            if (!revealed) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onReveal,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Reveal Answer")
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = card.answer,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        card.mnemonicOrRule?.let { rule ->
                            Text(
                                text = rule,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { onGrade(ReviewGrade.AGAIN) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Again")
                    }
                    Button(
                        onClick = { onGrade(ReviewGrade.GOOD) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Good")
                    }
                    OutlinedButton(
                        onClick = { onGrade(ReviewGrade.EASY) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Easy")
                    }
                }
            }
        }
    }
}

@Composable
private fun SingleExamDrillView(
    question: ExamQuestion,
    questionNumber: Int,
    totalQuestions: Int,
    selectedChoice: Int,
    onSelectChoice: (Int) -> Unit,
    onNextQuestion: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Question $questionNumber of $totalQuestions · ${question.topic}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            question.rawSnippet?.let { snippet ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        text = snippet,
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Text(
                text = question.prompt,
                style = MaterialTheme.typography.titleMedium,
            )

            question.choices.forEachIndexed { idx, choice ->
                val answered = selectedChoice != -1
                val isCorrectChoice = idx == question.correctIndex
                val isUserPick = idx == selectedChoice

                val borderColor = when {
                    !answered -> MaterialTheme.colorScheme.outlineVariant
                    isCorrectChoice -> MaterialTheme.colorScheme.primary
                    isUserPick -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
                val bgColor = when {
                    !answered -> MaterialTheme.colorScheme.surface
                    isCorrectChoice -> MaterialTheme.colorScheme.primaryContainer
                    isUserPick -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surface
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !answered) { onSelectChoice(idx) },
                    shape = RoundedCornerShape(10.dp),
                    color = bgColor,
                    border = BorderStroke(1.dp, borderColor),
                ) {
                    Text(
                        text = choice,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
            }

            if (selectedChoice != -1) {
                val correct = selectedChoice == question.correctIndex
                Text(
                    text = if (correct) "Correct" else "Review Explanation",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (correct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
                Text(
                    text = question.explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = onNextQuestion,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Next Question")
                }
            }
        }
    }
}
