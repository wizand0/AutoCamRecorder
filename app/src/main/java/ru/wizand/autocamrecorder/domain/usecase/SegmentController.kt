package ru.wizand.autocamrecorder.domain.usecase

import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil

data class SegmentPlan(
    val segmentMinutes: Int,
    val sessionLimitMinutes: Int,
) {
    val hasSessionLimit: Boolean get() = sessionLimitMinutes > 0

    fun sessionLimitMs(): Long = sessionLimitMinutes.toLong() * 60_000

    fun segmentMs(): Long = segmentMinutes.toLong() * 60_000

    fun expectedSegments(): Int = if (hasSessionLimit) {
        ceil(sessionLimitMs().toDouble() / segmentMs()).toInt().coerceAtLeast(1)
    } else {
        0
    }
}

sealed interface SegmentDecision {
    data object Continue : SegmentDecision
    data object FinishSession : SegmentDecision
}

@Singleton
class SegmentController @Inject constructor() {

    fun createPlan(segmentMinutes: Int, sessionLimitMinutes: Int): SegmentPlan {
        require(segmentMinutes in listOf(5, 10, 15)) { "Unsupported segment length: $segmentMinutes" }
        require(sessionLimitMinutes == 0 || sessionLimitMinutes in listOf(10, 20, 60, 120)) {
            "Unsupported session limit: $sessionLimitMinutes"
        }
        return SegmentPlan(segmentMinutes, sessionLimitMinutes)
    }

    fun nextSegmentIndex(completedSegments: Int): Int = completedSegments + 1

    fun shouldFinishSession(plan: SegmentPlan, elapsedMs: Long): SegmentDecision =
        if (plan.hasSessionLimit && elapsedMs >= plan.sessionLimitMs()) {
            SegmentDecision.FinishSession
        } else {
            SegmentDecision.Continue
        }

    fun shouldRotateSegment(elapsedInCurrentSegmentMs: Long, plan: SegmentPlan): Boolean =
        elapsedInCurrentSegmentMs >= plan.segmentMs()
}
