package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.domain.LateNightPullBack
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LateNightPullBackTest {

    private fun input(
        lateNightEnabled: Boolean = true,
        usageEnabled: Boolean = true,
        usageAuthorized: Boolean = true,
        hasWatchedApps: Boolean = true,
        alreadyFiredTonight: Boolean = false,
        foregroundPackage: String? = "com.reader.app",
        watchedPackages: Set<String> = setOf("com.reader.app"),
        isInteractive: Boolean = true,
    ) = LateNightPullBack.Input(
        lateNightEnabled, usageEnabled, usageAuthorized, hasWatchedApps,
        alreadyFiredTonight, foregroundPackage, watchedPackages, isInteractive,
    )

    @Test
    fun `fires when all gates pass and a watched app is in front`() {
        assertTrue(LateNightPullBack.shouldFire(input()))
    }

    @Test
    fun `sub-switch off is a hard gate`() {
        assertFalse(LateNightPullBack.shouldFire(input(lateNightEnabled = false)))
    }

    @Test
    fun `usage master off blocks even when the sub-switch is on`() {
        assertFalse(LateNightPullBack.shouldFire(input(usageEnabled = false)))
    }

    @Test
    fun `no usage permission blocks`() {
        assertFalse(LateNightPullBack.shouldFire(input(usageAuthorized = false)))
    }

    @Test
    fun `no watched apps blocks`() {
        assertFalse(LateNightPullBack.shouldFire(input(hasWatchedApps = false)))
    }

    @Test
    fun `already fired tonight blocks the second attempt`() {
        assertFalse(LateNightPullBack.shouldFire(input(alreadyFiredTonight = true)))
    }

    @Test
    fun `screen off blocks`() {
        assertFalse(LateNightPullBack.shouldFire(input(isInteractive = false)))
    }

    @Test
    fun `no foreground app blocks`() {
        assertFalse(LateNightPullBack.shouldFire(input(foregroundPackage = null)))
    }

    @Test
    fun `foreground app not on the watch list blocks`() {
        assertFalse(LateNightPullBack.shouldFire(input(foregroundPackage = "com.other.app")))
    }
}
