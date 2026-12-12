package io.github.watsonagenda.moonbell.domain

/**
 * The late-night quiet pull-back (评审 §4 P0 第三条): at lights-out +90 and
 * +180 minutes, if a watched app is still in the foreground, post one quiet
 * notification with two exit actions. The confirmation ("I'm in bed") is a
 * process checkpoint, not the end of the night — these checks fire after it.
 */
object LateNightPullBack {

    /** At most one fire per checkpoint per night; the receiver owns the flag. */
    const val OFFSET_90_MINUTES = 90L
    const val OFFSET_180_MINUTES = 180L

    data class Input(
        val lateNightEnabled: Boolean,
        val usageEnabled: Boolean,
        val usageAuthorized: Boolean,
        val hasWatchedApps: Boolean,
        val alreadyFiredTonight: Boolean,
        val foregroundPackage: String?,
        val watchedPackages: Set<String>,
        val isInteractive: Boolean,
    )

    fun shouldFire(input: Input): Boolean = input.lateNightEnabled &&
        input.usageEnabled &&
        input.usageAuthorized &&
        input.hasWatchedApps &&
        !input.alreadyFiredTonight &&
        input.isInteractive &&
        input.foregroundPackage != null &&
        input.foregroundPackage in input.watchedPackages
}
