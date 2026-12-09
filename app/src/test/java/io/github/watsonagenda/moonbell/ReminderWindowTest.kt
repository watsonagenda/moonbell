package io.github.watsonagenda.moonbell.alarm

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderWindowTest {

    @Test
    fun `the window reseeds only while it still covers seven nights`() {
        // Armed through day 20650 (seven nights from 20644): still fresh later
        // the same day, expired as soon as a full window no longer fits — so
        // the chain actually tops up about once a day.
        assertFalse(windowExpired(armedThroughEpochDay = 20650L, todayEpochDay = 20644L))
        assertTrue(windowExpired(armedThroughEpochDay = 20650L, todayEpochDay = 20645L))
        assertTrue(windowExpired(armedThroughEpochDay = 20650L, todayEpochDay = 20651L))
    }

    @Test
    fun `a never-armed window always reseeds`() {
        assertTrue(windowExpired(armedThroughEpochDay = 0L, todayEpochDay = 20644L))
    }
}
