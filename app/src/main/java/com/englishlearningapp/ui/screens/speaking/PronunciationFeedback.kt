package com.englishlearningapp.ui.screens.speaking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.englishlearningapp.R
import com.englishlearningapp.data.remote.dto.speaking.PronunciationScoreDto
import com.englishlearningapp.data.remote.dto.speaking.PronunciationWordErrorDto

@Composable
internal fun PronunciationFeedback(
    score: PronunciationScoreDto,
    referenceText: String?,
    transcript: String?
) {
    val differences = score.differences
    val errors = differences?.errors.orEmpty().ifEmpty {
        deriveWordErrors(
            referenceText = referenceText,
            transcript = transcript,
            expectedPhonemes = differences?.expectedPhonemes.orEmpty(),
            heardPhonemes = differences?.transcribedPhonemes.orEmpty()
        )
    }
    val suggestions = score.learningSuggestions.orEmpty()

    if (errors.isNotEmpty()) {
        Text(
            text = stringResource(R.string.speaking_words_to_practice),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.speaking_ipa_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        errors.forEach { error ->
            val correctIpa = error.expectedIpa ?: error.expected.asIpaDisplay()
            val heardIpa = error.heardIpa ?: error.actual.asIpaDisplay()

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = error.word.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    error.heardWord?.takeIf {
                        it.isNotBlank() && !it.equals(error.word, ignoreCase = true)
                    }?.let {
                        Text(stringResource(R.string.speaking_recognized_word, it))
                    }
                    correctIpa?.let {
                        Text(
                            text = stringResource(R.string.speaking_correct_ipa, it),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    heardIpa?.let {
                        Text(stringResource(R.string.speaking_heard_ipa, it))
                    }
                    error.guidance?.takeIf(String::isNotBlank)?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    error.soundTips.orEmpty().forEach { tip ->
                        Text(
                            text = stringResource(R.string.speaking_sound_tip, tip),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (suggestions.isNotEmpty()) {
        Text(
            text = stringResource(R.string.speaking_learning_suggestions),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        suggestions.forEach { suggestion ->
            Text(
                text = stringResource(R.string.speaking_suggestion_item, suggestion),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

private fun String?.asIpaDisplay(): String? {
    val value = this?.trim()?.trim('/', '[', ']')?.takeIf(String::isNotBlank) ?: return null
    return "/$value/"
}

private fun deriveWordErrors(
    referenceText: String?,
    transcript: String?,
    expectedPhonemes: List<String>,
    heardPhonemes: List<String>
): List<PronunciationWordErrorDto> {
    if (expectedPhonemes.isEmpty() || heardPhonemes.isEmpty()) return emptyList()

    val wordPattern = Regex("[A-Za-z'-]+")
    val expectedWords = wordPattern.findAll(referenceText.orEmpty()).map { it.value }.toList()
    val heardWords = wordPattern.findAll(transcript.orEmpty()).map { it.value }.toList()
    val count = maxOf(expectedWords.size, expectedPhonemes.size, heardPhonemes.size)

    return (0 until count).mapNotNull { index ->
        val expected = expectedPhonemes.getOrNull(index).orEmpty()
        val heard = heardPhonemes.getOrNull(index).orEmpty()
        if (expected == heard) return@mapNotNull null

        val word = expectedWords.getOrNull(index) ?: return@mapNotNull null
        PronunciationWordErrorDto(
            word = word,
            heardWord = heardWords.getOrNull(index),
            expected = expected,
            actual = heard,
            expectedIpa = expected.asIpaDisplay(),
            heardIpa = heard.asIpaDisplay(),
            guidance = "Compare the two IPA forms, repeat the word three times, then read the full sentence again."
        )
    }
}
