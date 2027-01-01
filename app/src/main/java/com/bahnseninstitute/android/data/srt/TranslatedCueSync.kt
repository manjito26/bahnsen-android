package com.bahnseninstitute.android.data.srt

/**
 * Spanish voice tracks are ~1.5× the English length while `es/v1` SRTs still
 * carry English timestamps. When audio duration and the last cue diverge by
 * more than 15%, stretch cues across the audio duration weighted by each cue's
 * character length — same algorithm as the live Collection player.
 */
object TranslatedCueSync {
    const val MIN_DURATION_MS = 30_000L
    const val DIVERGENCE = 0.15

    fun maybeResync(cues: List<SrtCue>, audioDurationMs: Long): List<SrtCue> {
        if (cues.size < 2) return cues
        if (audioDurationMs < MIN_DURATION_MS) return cues
        val rawEnd = cues.maxOf { it.endMs }
        if (rawEnd < MIN_DURATION_MS) return cues
        val ratioDiff = kotlin.math.abs(audioDurationMs - rawEnd).toDouble() / rawEnd.toDouble()
        if (ratioDiff <= DIVERGENCE) return cues
        val weights = cues.map { maxOf(1, it.text.trim().length) }
        val totalWeight = weights.sum().toLong()
        if (totalWeight <= 0L) return cues
        var acc = 0L
        return cues.mapIndexed { index, cue ->
            val start = (acc * audioDurationMs) / totalWeight
            acc += weights[index]
            val end = (acc * audioDurationMs) / totalWeight
            cue.copy(startMs = start, endMs = maxOf(end, start))
        }
    }
}
