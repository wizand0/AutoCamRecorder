package ru.wizand.autocamrecorder.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SegmentControllerTest {

    private val controller = SegmentController()

    @Test
    fun `plan calculates expected segments for 60 min with 10 min fragments`() {
        val plan = controller.createPlan(segmentMinutes = 10, sessionLimitMinutes = 60)
        assertEquals(6, plan.expectedSegments())
    }

    @Test
    fun `plan calculates expected segments for 20 min with 15 min fragments`() {
        val plan = controller.createPlan(segmentMinutes = 15, sessionLimitMinutes = 20)
        assertEquals(2, plan.expectedSegments())
    }

    @Test
    fun `unlimited session has no expected count`() {
        val plan = controller.createPlan(segmentMinutes = 5, sessionLimitMinutes = 0)
        assertFalse(plan.hasSessionLimit)
        assertEquals(0, plan.expectedSegments())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects unsupported segment length`() {
        controller.createPlan(segmentMinutes = 7, sessionLimitMinutes = 60)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects unsupported session limit`() {
        controller.createPlan(segmentMinutes = 10, sessionLimitMinutes = 30)
    }

    @Test
    fun `rotation triggers when segment time reached`() {
        val plan = controller.createPlan(5, 0)
        assertFalse(controller.shouldRotateSegment(4 * 60_000L, plan))
        assertTrue(controller.shouldRotateSegment(5 * 60_000L, plan))
    }

    @Test
    fun `session finishes at limit`() {
        val plan = controller.createPlan(10, 20)
        assertEquals(SegmentDecision.Continue, controller.shouldFinishSession(plan, 19 * 60_000L))
        assertEquals(SegmentDecision.FinishSession, controller.shouldFinishSession(plan, 20 * 60_000L))
    }

    @Test
    fun `unlimited session never finishes by timer`() {
        val plan = controller.createPlan(5, 0)
        assertEquals(SegmentDecision.Continue, controller.shouldFinishSession(plan, 10L * 60 * 60_000))
    }

    @Test
    fun `segment index increments after completion`() {
        assertEquals(1, controller.nextSegmentIndex(0))
        assertEquals(7, controller.nextSegmentIndex(6))
    }
}
