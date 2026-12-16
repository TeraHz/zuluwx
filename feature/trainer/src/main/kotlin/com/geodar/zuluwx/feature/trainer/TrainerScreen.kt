package com.geodar.zuluwx.feature.trainer

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.geodar.zuluwx.core.parser.study.MasteryCardState
import com.geodar.zuluwx.core.parser.study.ReviewGrade

@Composable
fun TrainerScreen(
    masteryMap: Map<String, MasteryCardState>,
    onReviewFlashcard: (String, ReviewGrade) -> Unit,
    nowEpochMs: Long = System.currentTimeMillis(),
    modifier: Modifier = Modifier,
) {
    Text("TrainerScreen unimplemented", modifier = modifier)
}
