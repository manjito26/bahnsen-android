package com.bahnseninstitute.android.data.srt

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Maps a playback position from one audio version's captions to another's by
 * matching the active sentence, not raw milliseconds. Rendered (`v2/audio`)
 * files often trim a short intro and run a few percent faster than Original.
 */
object TranscriptPositionMatcher {
    const val MATCH_THRESHOLD = 0.22
    private const val SHORT_CUE_MS = 1_800L
    private const val LOCALITY_PENALTY = 0.45

    fun mapPositionMs(
        sourceCues: List<SrtCue>,
        sourcePositionMs: Long,
        targetCues: List<SrtCue>,
        sourceDurationMs: Long? = null,
        targetDurationMs: Long? = null,
    ): Long {
        val position = sourcePositionMs.coerceAtLeast(0)
        if (sourceCues.isEmpty() || targetCues.isEmpty()) {
            return fallback(position, sourceCues, targetCues, sourceDurationMs, targetDurationMs)
        }
        val sourceTokens = tokenize(sourceQueryText(sourceCues, position))
        if (sourceTokens.isEmpty()) {
            return fallback(position, sourceCues, targetCues, sourceDurationMs, targetDurationMs)
        }
        val sourceTotal = totalMs(sourceCues, sourceDurationMs)
        val sourceProgress = progress(position, sourceTotal)
        val targetTotal = totalMs(targetCues, targetDurationMs)

        var bestScore = Double.NEGATIVE_INFINITY
        var bestStart = -1L
        for (i in targetCues.indices) {
            val single = targetCues[i]
            val singleScore = scoreCandidate(
                sourceTokens,
                tokenize(single.text),
                sourceProgress,
                progress(single.startMs, targetTotal),
            )
            if (singleScore > bestScore) {
                bestScore = singleScore
                bestStart = single.startMs
            }
            if (i + 1 < targetCues.size) {
                val pair = targetCues[i]
                val next = targetCues[i + 1]
                val pairScore = scoreCandidate(
                    sourceTokens,
                    tokenize("${pair.text} ${next.text}"),
                    sourceProgress,
                    progress(pair.startMs, targetTotal),
                )
                if (pairScore > bestScore) {
                    bestScore = pairScore
                    bestStart = pair.startMs
                }
            }
        }
        if (bestScore >= MATCH_THRESHOLD && bestStart >= 0L) {
            return bestStart.coerceAtLeast(0L)
        }
        return fallback(position, sourceCues, targetCues, sourceDurationMs, targetDurationMs)
    }

    internal fun normalize(text: String): String =
        text.lowercase()
            .replace(SPEAKER_TAG, " ")
            .replace(NON_WORD, " ")
            .replace(WHITESPACE, " ")
            .trim()

    internal fun tokenize(text: String): List<String> =
        normalize(text).split(' ').filter { it.isNotBlank() }

    private fun sourceQueryText(cues: List<SrtCue>, positionMs: Long): String {
        val idx = SrtParser.currentIndex(cues, positionMs)
        if (idx < 0) return ""
        val cue = cues[idx]
        val tokens = tokenize(cue.text)
        val short = (cue.endMs - cue.startMs) < SHORT_CUE_MS || tokens.size <= 5
        if (!short) return cue.text
        val from = (idx - 1).coerceAtLeast(0)
        val to = (idx + 1).coerceAtMost(cues.lastIndex)
        return cues.subList(from, to + 1).joinToString(" ") { it.text }
    }

    private fun scoreCandidate(
        sourceTokens: List<String>,
        targetTokens: List<String>,
        sourceProgress: Double,
        targetProgress: Double,
    ): Double {
        val text = textScore(sourceTokens, targetTokens)
        val distance = abs(sourceProgress - targetProgress)
        return text - LOCALITY_PENALTY * distance
    }

    private fun textScore(source: List<String>, target: List<String>): Double {
        if (source.isEmpty() || target.isEmpty()) return 0.0
        val sourceSet = source.toSet()
        val targetSet = target.toSet()
        val intersection = sourceSet.intersect(targetSet).size.toDouble()
        val union = sourceSet.union(targetSet).size.toDouble()
        val jaccard = if (union == 0.0) 0.0 else intersection / union
        val precision = intersection / targetSet.size
        val recall = intersection / sourceSet.size
        val f1 = if (precision + recall == 0.0) 0.0 else 2.0 * precision * recall / (precision + recall)
        val sourceBi = bigrams(source)
        val targetBi = bigrams(target)
        val bigram = if (sourceBi.isEmpty() || targetBi.isEmpty()) {
            0.0
        } else {
            sourceBi.intersect(targetBi).size.toDouble() / min(sourceBi.size, targetBi.size)
        }
        val run = longestCommonRun(source, target).toDouble() /
            max(source.size, target.size).coerceAtLeast(1)
        return 0.45 * f1 + 0.20 * jaccard + 0.20 * bigram + 0.15 * run
    }

    private fun bigrams(tokens: List<String>): Set<String> =
        tokens.zipWithNext { a, b -> "$a $b" }.toSet()

    private fun longestCommonRun(a: List<String>, b: List<String>): Int {
        var best = 0
        for (i in a.indices) {
            for (j in b.indices) {
                var k = 0
                while (i + k < a.size && j + k < b.size && a[i + k] == b[j + k]) k++
                if (k > best) best = k
            }
        }
        return best
    }

    private fun fallback(
        positionMs: Long,
        sourceCues: List<SrtCue>,
        targetCues: List<SrtCue>,
        sourceDurationMs: Long?,
        targetDurationMs: Long?,
    ): Long {
        val sourceTotal = totalMs(sourceCues, sourceDurationMs)
        val targetTotal = totalMs(targetCues, targetDurationMs)
        if (sourceTotal > 0L && targetTotal > 0L) {
            return ((positionMs.toDouble() / sourceTotal) * targetTotal).toLong().coerceAtLeast(0L)
        }
        return positionMs.coerceAtLeast(0L)
    }

    private fun totalMs(cues: List<SrtCue>, durationMs: Long?): Long {
        val fromDuration = durationMs?.takeIf { it > 0L }
        if (fromDuration != null) return fromDuration
        return cues.lastOrNull()?.endMs?.takeIf { it > 0L } ?: 0L
    }

    private fun progress(positionMs: Long, totalMs: Long): Double =
        if (totalMs > 0L) positionMs.toDouble() / totalMs else 0.0

    private val SPEAKER_TAG = Regex("""\[[^]]*\]""")
    private val NON_WORD = Regex("""[^\p{L}\p{N}']+""")
    private val WHITESPACE = Regex("""\s+""")
}
