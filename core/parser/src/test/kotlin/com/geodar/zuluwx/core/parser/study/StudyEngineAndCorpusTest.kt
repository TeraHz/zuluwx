package com.geodar.zuluwx.core.parser.study

import com.geodar.zuluwx.core.parser.UniversalWeatherDecoder
import com.geodar.zuluwx.core.parser.model.WeatherProductType
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class StudyEngineAndCorpusTest {

    @Test
    fun `spaced repetition expands intervals on GOOD_EASY and resets due date on AGAIN`() {
        val t0 = 1_700_000_000_000L
        val firstGood = StudyEngine.reviewCard(null, "WX:BR", ReviewGrade.GOOD, t0)
        assertThat(firstGood.repetitions).isEqualTo(1)
        assertThat(firstGood.intervalDays).isAtLeast(1)
        assertThat(firstGood.correctCount).isEqualTo(1)
        assertThat(firstGood.nextDueEpochMs).isGreaterThan(t0)

        val secondEasy = StudyEngine.reviewCard(firstGood, "WX:BR", ReviewGrade.EASY, firstGood.nextDueEpochMs)
        assertThat(secondEasy.repetitions).isEqualTo(2)
        assertThat(secondEasy.intervalDays).isGreaterThan(firstGood.intervalDays)

        val lapse = StudyEngine.reviewCard(secondEasy, "WX:BR", ReviewGrade.AGAIN, secondEasy.nextDueEpochMs)
        assertThat(lapse.repetitions).isEqualTo(0)
        assertThat(lapse.incorrectCount).isEqualTo(1)
        assertThat(lapse.nextDueEpochMs).isAtMost(secondEasy.nextDueEpochMs + 15 * 60_000L)
    }

    private val forbiddenCommercialSubstring = "sp" + "orty"

    @Test
    fun `flashcards and FAA PPL exam bank contain zero commercial brand names and valid answers`() {
        assertThat(StudyEngine.flashcards.size).isAtLeast(35)
        assertThat(StudyEngine.examQuestions.size).isAtLeast(25)

        for (q in StudyEngine.examQuestions) {
            assertThat(q.choices.size).isAtLeast(3)
            assertThat(q.correctIndex).isIn(q.choices.indices)
            assertThat(q.explanation).isNotEmpty()
            val combined = "${q.topic} ${q.prompt} ${q.choices.joinToString()} ${q.explanation}".lowercase()
            assertThat(combined).doesNotContain(forbiddenCommercialSubstring)
        }

        for (f in StudyEngine.flashcards) {
            val combined = "${f.question} ${f.answer} ${f.mnemonicOrRule.orEmpty()}".lowercase()
            assertThat(combined).doesNotContain(forbiddenCommercialSubstring)
        }
    }

    @Test
    fun `bundled offline golden corpus has 100+ reports across all product types and every entry decodes cleanly`() {
        val corpus = GoldenWeatherCorpus.ALL
        assertThat(corpus.size).isAtLeast(100)

        val typesCovered = corpus.map { it.productType }.toSet()
        assertThat(typesCovered).containsAtLeast(
            WeatherProductType.METAR,
            WeatherProductType.SPECI,
            WeatherProductType.TAF,
            WeatherProductType.PIREP,
            WeatherProductType.WINDS_ALOFT,
            WeatherProductType.NOTAM,
            WeatherProductType.AIRMET,
            WeatherProductType.SIGMET,
            WeatherProductType.CONVECTIVE_SIGMET,
        )

        for (entry in corpus) {
            val decoded = UniversalWeatherDecoder.decode(entry.rawText)
            assertThat(decoded.productType).isEqualTo(entry.productType)
            assertThat(decoded.tokens).isNotEmpty()
            assertThat(entry.title.lowercase()).doesNotContain(forbiddenCommercialSubstring)
        }
    }
}
