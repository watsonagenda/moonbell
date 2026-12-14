package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.wear.SurfacePush
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The watch companion is a build-flavor fact: only the play variant packs the Wear
 * Data Layer and the bridge service that speaks to it, the foss variant has
 * neither. The one thing a unit test can hold onto without a device is that the
 * entry point both variants must provide exists and answers. Which answer is
 * correct depends on the flavor the test APK came from — CI compiles the play
 * variant for unit tests, so that APK must report the bridge as available; a foss
 * variant that lost the seam fails to compile instead of silently dropping watch
 * pushes.
 */
class WatchCompanionAvailabilityTest {

    @Test
    fun `play variant reports the watch companion it ships`() {
        assertTrue(SurfacePush.watchCompanionAvailable)
    }
}
