package com.geodar.zuluwx.core.parser.study

import com.geodar.zuluwx.core.parser.model.WeatherProductType
import kotlinx.serialization.Serializable

@Serializable
enum class ReviewGrade {
    AGAIN,
    HARD,
    GOOD,
    EASY,
}

@Serializable
data class MasteryCardState(
    val tokenId: String,
    val easinessFactor: Double = 2.5,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val lastReviewedEpochMs: Long = 0L,
    val nextDueEpochMs: Long = 0L,
)

@Serializable
data class FlashcardPrompt(
    val tokenId: String,
    val codeExample: String,
    val category: String,
    val question: String,
    val answer: String,
    val mnemonicOrRule: String? = null,
)

@Serializable
data class ExamQuestion(
    val id: String,
    val topic: String,
    val rawSnippet: String? = null,
    val prompt: String,
    val choices: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

@Serializable
data class CorpusEntry(
    val id: String,
    val title: String,
    val productType: WeatherProductType,
    val tags: List<String>,
    val rawText: String,
)

object StudyEngine {
    val flashcards: List<FlashcardPrompt>
        get() = throw UnsupportedOperationException("StudyEngine.flashcards not yet implemented")

    val examQuestions: List<ExamQuestion>
        get() = throw UnsupportedOperationException("StudyEngine.examQuestions not yet implemented")

    fun reviewCard(
        previous: MasteryCardState?,
        tokenId: String,
        grade: ReviewGrade,
        nowEpochMs: Long,
    ): MasteryCardState {
        throw UnsupportedOperationException("StudyEngine.reviewCard not yet implemented")
    }

    fun selectDueFlashcards(
        progress: Map<String, MasteryCardState>,
        nowEpochMs: Long,
        limit: Int = 15,
    ): List<FlashcardPrompt> {
        throw UnsupportedOperationException("StudyEngine.selectDueFlashcards not yet implemented")
    }
}

object GoldenWeatherCorpus {
    val ALL: List<CorpusEntry>
        get() = throw UnsupportedOperationException("GoldenWeatherCorpus.ALL not yet implemented")
}
