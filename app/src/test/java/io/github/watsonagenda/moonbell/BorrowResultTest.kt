package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.data.BorrowResult
import io.github.watsonagenda.moonbell.data.decideBorrow
import org.junit.Assert.assertEquals
import org.junit.Test

class BorrowResultTest {

    @Test
    fun `granted result reports used minutes after the new borrow`() {
        assertEquals(
            BorrowResult(granted = true, usedTonight = 15, usedThisWeek = 25),
            decideBorrow(
                nightlyAllowance = 15,
                weeklyAllowance = 60,
                tonightUsed = 10,
                weekUsed = 20,
                minutes = 5,
            ),
        )
    }

    @Test
    fun `denied result preserves used minutes without adding time`() {
        assertEquals(
            BorrowResult(granted = false, usedTonight = 12, usedThisWeek = 55),
            decideBorrow(
                nightlyAllowance = 15,
                weeklyAllowance = 60,
                tonightUsed = 12,
                weekUsed = 55,
                minutes = 5,
            ),
        )
    }
}
