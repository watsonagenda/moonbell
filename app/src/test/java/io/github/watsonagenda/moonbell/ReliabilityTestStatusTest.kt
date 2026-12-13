package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.alarm.ReliabilityTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ReliabilityTestStatusTest {

    @Test
    fun `no scheduled test is idle`() {
        assertEquals(
            ReliabilityTest.Status.IDLE,
            ReliabilityTest.status(scheduledAt = 0L, deliveredAt = 0L, nowMs = 100_000L),
        )
    }

    @Test
    fun `test within delivery window is pending`() {
        assertEquals(
            ReliabilityTest.Status.PENDING,
            ReliabilityTest.status(scheduledAt = 1_000L, deliveredAt = 0L, nowMs = 90_999L),
        )
    }

    @Test
    fun `receipt at or after request is delivered`() {
        assertEquals(
            ReliabilityTest.Status.DELIVERED,
            ReliabilityTest.status(scheduledAt = 1_000L, deliveredAt = 2_000L, nowMs = 3_000L),
        )
    }

    @Test
    fun `receipt before request does not prove delivery`() {
        assertEquals(
            ReliabilityTest.Status.PENDING,
            ReliabilityTest.status(scheduledAt = 2_000L, deliveredAt = 1_000L, nowMs = 3_000L),
        )
    }

    @Test
    fun `fresh receipt remains delivered after the wait window`() {
        assertEquals(
            ReliabilityTest.Status.DELIVERED,
            ReliabilityTest.status(scheduledAt = 1_000L, deliveredAt = 90_000L, nowMs = 200_000L),
        )
    }

    @Test
    fun `missing receipt at timeout is dropped`() {
        assertEquals(
            ReliabilityTest.Status.DROPPED,
            ReliabilityTest.status(scheduledAt = 1_000L, deliveredAt = 0L, nowMs = 91_000L),
        )
    }

    @Test
    fun `receipt at timeout is stale`() {
        assertEquals(
            ReliabilityTest.Status.DROPPED,
            ReliabilityTest.status(scheduledAt = 1_000L, deliveredAt = 91_000L, nowMs = 200_000L),
        )
    }
}
