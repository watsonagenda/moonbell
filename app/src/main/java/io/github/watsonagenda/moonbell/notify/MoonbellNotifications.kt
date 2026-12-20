package io.github.watsonagenda.moonbell.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import io.github.watsonagenda.moonbell.BedtimeActivity
import io.github.watsonagenda.moonbell.BorrowActivity
import io.github.watsonagenda.moonbell.MainActivity
import io.github.watsonagenda.moonbell.PullBackActivity
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.WarmSettingsActivity
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.data.Diagnostics
import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.domain.Escalation
import io.github.watsonagenda.moonbell.domain.PullBackGate
import io.github.watsonagenda.moonbell.domain.RitualStepKind
import io.github.watsonagenda.moonbell.domain.RitualStepSpec
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import java.time.LocalDate
import java.time.ZoneId

object MoonbellNotifications {

    const val CHANNEL_WIND_DOWN = "wind_down"
    const val CHANNEL_WIND_DOWN_QUIET = "wind_down_quiet"
    const val CHANNEL_BEDTIME = "bedtime"
    const val CHANNEL_USAGE = "usage_nudge"

    /**
     * Dedicated channel for the v2.9 pull-back. It must be created at
     * IMPORTANCE_HIGH because Android only produces a heads-up banner (the one
     * thing that reliably appears over another app) on a HIGH channel, and a
     * channel's importance can never be raised after creation — so the ordinary
     * IMPORTANCE_DEFAULT [CHANNEL_USAGE] cannot host it.
     */
    const val CHANNEL_PULL_BACK = "pull_back"
    const val CHANNEL_WARM_SCREEN = "warm_screen"
    const val CHANNEL_LATE_NIGHT = "late_night"
    const val CHANNEL_EYE_CARE = "eye_care"
    const val CHANNEL_MORNING = "morning"
    const val CHANNEL_WHITE_SPACE = "white_space"
    const val CHANNEL_WIND_DOWN_LIVE = "wind_down_live"
    private const val ID_STEP_BASE = 400
    const val ID_FIFTEEN_MORE = 570
    const val ID_TOMORROW_NOTE = 575
    const val ID_USAGE = 450
    const val ID_EYE_CARE = 470
    const val ID_WHITE_SPACE = 580
    const val ID_BEDTIME = 500
    const val ID_MORNING = 550
    const val ID_CAPSULE = 420
    const val ID_WARM = 452
    const val ID_LATE_NIGHT = 490
    const val ID_TEST = 560

    fun ensureChannels(context: Context) {
        val strings = AppLanguage.wrap(context)
        val manager = strings.getSystemService(NotificationManager::class.java)

        val windDown = NotificationChannel(
            CHANNEL_WIND_DOWN,
            strings.getString(R.string.notification_channel_wind_down),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = strings.getString(R.string.notification_channel_wind_down_desc)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .build(),
            )
            enableVibration(true)
        }

        // T-90 is a cue that work is ending, not an alert to answer. It is
        // deliberately silent so the ladder can begin without pulling the user
        // back into the phone.
        val windDownQuiet = NotificationChannel(
            CHANNEL_WIND_DOWN_QUIET,
            strings.getString(R.string.notification_channel_wind_down_quiet),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = strings.getString(R.string.notification_channel_wind_down_quiet_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        val bedtime = NotificationChannel(
            CHANNEL_BEDTIME,
            strings.getString(R.string.notification_channel_bedtime),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = strings.getString(R.string.notification_channel_bedtime_desc)
            // USAGE_ALARM lets the bedtime channel sound through Do Not Disturb when
            // the system's "allow alarms" switch is on — no notification policy access needed.
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build(),
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 350, 180, 350)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        val usage = NotificationChannel(
            CHANNEL_USAGE,
            strings.getString(R.string.notification_channel_usage),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = strings.getString(R.string.notification_channel_usage_desc)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .build(),
            )
            enableVibration(true)
        }

        val pullBack = NotificationChannel(
            CHANNEL_PULL_BACK,
            strings.getString(R.string.notification_channel_pull_back),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = strings.getString(R.string.notification_channel_pull_back_desc)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .build(),
            )
            enableVibration(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        val warmScreen = NotificationChannel(
            CHANNEL_WARM_SCREEN,
            strings.getString(R.string.notification_channel_warm_screen),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = strings.getString(R.string.notification_channel_warm_screen_desc)
            // A quiet comfort tip, not an alarm: no sound, no vibration.
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        // Late-night quiet pull-back: fires after the bedtime confirmation, so
        // it must not wake the user — IMPORTANCE_DEFAULT, no sound, no vibration.
        val lateNight = NotificationChannel(
            CHANNEL_LATE_NIGHT,
            strings.getString(R.string.notification_channel_late_night),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = strings.getString(R.string.notification_channel_late_night_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        val morning = NotificationChannel(
            CHANNEL_MORNING,
            strings.getString(R.string.notification_channel_morning),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = strings.getString(R.string.notification_channel_morning_desc)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .build(),
            )
            enableVibration(true)
        }

        val live = NotificationChannel(
            CHANNEL_WIND_DOWN_LIVE,
            strings.getString(R.string.notification_channel_live),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = strings.getString(R.string.notification_channel_live_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        // Daytime 20-20-20 reminders. Deliberately LOW and silent: the feature
        // is a gentle habit with a daily cap, and a channel's importance can
        // never be raised after creation, so it starts quiet by design.
        val eyeCare = NotificationChannel(
            CHANNEL_EYE_CARE,
            strings.getString(R.string.notification_channel_eye_care),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = strings.getString(R.string.notification_channel_eye_care_desc)
            setSound(null, null)
            enableVibration(false)
        }

        // Daytime white space: one quiet daily nudge that a pocket of
        // genuinely uncommitted time exists. LOW importance and silent —
        // it is a suggestion, not an alarm, and off by default.
        val whiteSpace = NotificationChannel(
            CHANNEL_WHITE_SPACE,
            strings.getString(R.string.notification_channel_white_space),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = strings.getString(R.string.notification_channel_white_space_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        manager.createNotificationChannels(
            listOf(
                windDown,
                windDownQuiet,
                bedtime,
                usage,
                pullBack,
                warmScreen,
                eyeCare,
                morning,
                live,
                lateNight,
                whiteSpace,
            ),
        )
    }

    fun showTest(context: Context) {
        if (!canPost(context)) return
        val strings = AppLanguage.wrap(context)
        val builder = NotificationCompat.Builder(context, CHANNEL_WIND_DOWN)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(strings.getString(R.string.test_notification_title))
            .setContentText(strings.getString(R.string.test_notification_text))
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
        notifyCompat(context, ID_TEST, builder.build())
    }

    fun showEyeCare(context: Context, text: String): Boolean {
        if (!canPost(context)) return false
        val strings = AppLanguage.wrap(context)
        val builder = NotificationCompat.Builder(context, CHANNEL_EYE_CARE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(strings.getString(R.string.eye_care_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
        return notifyCompat(context, ID_EYE_CARE, builder.build())
    }

    fun showMorningAnchor(context: Context): Boolean {
        if (!canPost(context)) return false
        val strings = AppLanguage.wrap(context)
        val text = strings.getString(R.string.morning_anchor_text)
        val builder = base(context, CHANNEL_MORNING)
            .setContentTitle(strings.getString(R.string.morning_anchor_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
        return notifyCompat(context, ID_MORNING, builder.build())
    }

    /** One quiet daily nudge: a pocket of genuinely uncommitted time exists. */
    fun showWhiteSpace(context: Context) {
        if (!canPost(context)) return
        val strings = AppLanguage.wrap(context)
        val text = strings.getString(R.string.white_space_text)
        val builder = base(context, CHANNEL_WHITE_SPACE)
            .setContentTitle(strings.getString(R.string.white_space_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
        notifyCompat(context, ID_WHITE_SPACE, builder.build())
    }

    /**
     * Ongoing "wind-down in progress" capsule. Implemented as an Android 16 Live
     * Update (ProgressStyle + promotion request) so ColorOS 16, MagicOS 10 and
     * community-reported HyperOS 3.1+ can surface it in their island/capsule; it
     * remains a silent ongoing notification everywhere else and mirrors to bands.
     */
    fun showWindDownStatus(
        context: Context,
        bedtimeMillis: Long,
        nightOf: LocalDate,
        minutesToBedtime: Long,
        nextStepTitle: String?,
        progressPercent: Int,
        points: List<Int>,
    ) {
        if (!canPost(context)) return
        val strings = AppLanguage.wrap(context)
        val duration = durationText(strings, minutesToBedtime)
        val text = if (nextStepTitle != null) {
            strings.getString(R.string.capsule_text, duration, nextStepTitle)
        } else {
            strings.getString(R.string.capsule_text_no_next, duration)
        }
        val style = NotificationCompat.ProgressStyle()
            .setStyledByProgress(false)
            .setProgress(progressPercent.coerceIn(0, 100))
            .setProgressTrackerIcon(
                IconCompat.createWithResource(context, R.drawable.ic_notification),
            )
        if (points.isNotEmpty()) {
            style.setProgressPoints(
                points.map { NotificationCompat.ProgressStyle.Point(it.coerceIn(1, 100)) },
            )
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_WIND_DOWN_LIVE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(strings.getString(R.string.capsule_title))
            .setContentText(text)
            .setStyle(style)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(openAppIntent(context))
            .setWhen(bedtimeMillis)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .addAction(
                NotificationCompat.Action(
                    0,
                    strings.getString(R.string.notif_action_im_in_bed),
                    ackIntent(strings, nightOf),
                ),
            )
        val manager = context.getSystemService(NotificationManager::class.java)
        val canPromote = Build.VERSION.SDK_INT >= 36 &&
            manager.canPostPromotedNotifications()
        if (canPromote) {
            builder.setRequestPromotedOngoing(true)
        }
        notifyCompat(context, ID_CAPSULE, builder.build())
        Diagnostics.log(
            context,
            "Live",
            "capsule sdk=${Build.VERSION.SDK_INT} canPromote=$canPromote " +
                "progress=$progressPercent points=${points.size}",
        )
    }

    fun cancelWindDownStatus(context: Context) {
        NotificationManagerCompat.from(context).cancel(ID_CAPSULE)
    }

    private fun durationText(context: Context, minutes: Long): String {
        val hours = minutes / 60
        val rest = minutes % 60
        return if (hours > 0) {
            context.getString(R.string.home_duration_hm, hours.toInt(), rest.toInt())
        } else {
            context.getString(R.string.home_duration_m, rest.toInt())
        }
    }

    fun showStep(context: Context, spec: RitualStepSpec, reminderTime: String? = null) {
        if (!canPost(context)) return
        val strings = AppLanguage.wrap(context)
        val title = strings.getString(spec.titleRes)
        val body = when {
            reminderTime == null -> strings.getString(spec.bodyRes)
            spec.kind == RitualStepKind.CUTOFF ->
                strings.getString(R.string.notif_cutoff_reminder_text, reminderTime)
            else ->
                strings.getString(R.string.notif_step_reminder_text, title, reminderTime, strings.getString(spec.bodyRes))
        }
        val channel = if (spec.key == "work_shutdown") CHANNEL_WIND_DOWN_QUIET else CHANNEL_WIND_DOWN
        val builder = base(context, channel)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
        if (spec.key == "phone_away") {
            builder.addAction(
                NotificationCompat.Action(
                    0,
                    strings.getString(R.string.notif_action_phone_put_away),
                    phonePutAwayIntent(context, stepNotificationId(spec)),
                ),
            )
        }
        notifyCompat(context, stepNotificationId(spec), builder.build())
    }

    fun showFifteenMore(context: Context) {
        if (!canPost(context)) return
        val strings = AppLanguage.wrap(context)
        val text = strings.getString(R.string.home_fifteen_more_check)
        val builder = base(context, CHANNEL_WIND_DOWN)
            .setContentTitle(strings.getString(R.string.home_still_winding_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
        notifyCompat(context, ID_FIFTEEN_MORE, builder.build())
    }

    fun showTomorrowNote(context: Context, note: String) {
        if (!canPost(context)) return
        val strings = AppLanguage.wrap(context)
        val text = strings.getString(R.string.home_tomorrow_note_reminder, note)
        val builder = base(context, CHANNEL_WIND_DOWN)
            .setContentTitle(strings.getString(R.string.home_tomorrow_note_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
        notifyCompat(context, ID_TOMORROW_NOTE, builder.build())
    }

    fun showBedtime(context: Context, settings: MoonbellSettings, nightOf: LocalDate) {
        if (!canPost(context)) return
        val strings = AppLanguage.wrap(context)
        val bedtime = SleepPlanEngine.bedtimeInstant(nightOf, settings.bedtime, ZoneId.systemDefault())
        val timeText = MoonbellFormat.time(context, bedtime.toLocalTime())
        val builder = base(context, CHANNEL_BEDTIME)
            .setContentTitle(strings.getString(R.string.notif_bedtime_title))
            .setContentText(strings.getString(R.string.notif_bedtime_text, timeText))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(strings.getString(R.string.notif_bedtime_text, timeText)),
            )
            .setOngoing(settings.strictMode)
        applyFullScreen(context, builder, settings, nightOf)
        addAckAction(strings, builder, nightOf)
        notifyCompat(context, ID_BEDTIME, builder.build())
    }

    fun showEscalation(
        context: Context,
        settings: MoonbellSettings,
        nightOf: LocalDate,
        index: Int,
    ) {
        if (!canPost(context)) return
        val strings = AppLanguage.wrap(context)
        val tier = Escalation.toneTier(index)
        val titleRes = when (tier) {
            1 -> R.string.notif_escalation_1_title
            2 -> R.string.notif_escalation_2_title
            else -> R.string.notif_escalation_3_title
        }
        val textRes = when (tier) {
            1 -> R.string.notif_escalation_1_text
            2 -> R.string.notif_escalation_2_text
            else -> R.string.notif_escalation_3_text
        }
        val text = strings.getString(textRes)
        val builder = base(context, CHANNEL_BEDTIME)
            .setContentTitle(strings.getString(titleRes))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(settings.strictMode)
        if (settings.strictMode && index == 2) {
            applyFullScreen(context, builder, settings, nightOf)
        }
        addAckAction(strings, builder, nightOf)
        notifyCompat(context, ID_BEDTIME, builder.build())
    }

    /**
     * The "wrap it up" check-in: shows the time spent plus one-tap replies
     * (and a budgeted "borrow 5 minutes" when the ledger still has room).
     * Returns whether the notification was actually posted.
     */
    fun showUsageNudge(
        context: Context,
        settings: MoonbellSettings,
        appLabel: String,
        usageTodayText: String,
        borrowAvailable: Boolean,
    ): Boolean {
        if (!canPost(context)) return false
        val strings = AppLanguage.wrap(context)
        val body = strings.getString(R.string.usage_nudge_text, usageTodayText)
        val builder = base(context, CHANNEL_USAGE)
            .setContentTitle(strings.getString(R.string.usage_nudge_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
        if (borrowAvailable) {
            val borrowIntent = if (settings.hardFrictionEnabled) {
                PendingIntent.getActivity(
                    context,
                    760_001,
                    Intent(context, BorrowActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        putExtra(BorrowActivity.EXTRA_APP_LABEL, appLabel)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            } else {
                usageBorrowIntent(context, appLabel)
            }
            builder.addAction(
                NotificationCompat.Action(
                    0,
                    strings.getString(R.string.usage_action_borrow),
                    borrowIntent,
                ),
            )
        }
        builder.addAction(
            NotificationCompat.Action(
                0,
                strings.getString(R.string.usage_action_video),
                usageReplyIntent(context, "video", 1, appLabel),
            ),
        )
        builder.addAction(
            NotificationCompat.Action(
                0,
                strings.getString(R.string.usage_action_chat),
                usageReplyIntent(context, "chat", 2, appLabel),
            ),
        )
        builder.addAction(
            NotificationCompat.Action(
                0,
                strings.getString(R.string.usage_action_work),
                usageReplyIntent(context, "work", 3, appLabel),
            ),
        )
        builder.addAction(
            NotificationCompat.Action(
                0,
                strings.getString(R.string.usage_action_reading),
                usageReplyIntent(context, "reading", 5, appLabel),
            ),
        )
        builder.addAction(
            NotificationCompat.Action(
                0,
                strings.getString(R.string.usage_action_stop),
                usageReplyIntent(context, "stop", 4, appLabel),
            ),
        )
        return notifyCompat(context, ID_USAGE, builder.build())
    }

    /**
     * v2.9 pull-back. Once a watched app has taken 45+ minutes in the evening
     * window, the next check-in becomes this high-priority heads-up instead of
     * the ordinary nudge — the one notification type that reliably appears over
     * another foreground app. Tapping the banner (or the notification in the
     * shade) opens the full "Time to wrap up" page; the shade carries the same
     * two exits. The notification reuses [ID_USAGE]: it replaces the pending
     * check-in in the same slot.
     */
    fun showPullBack(
        context: Context,
        appLabel: String,
        usageText: String,
        packageName: String,
    ): Boolean {
        if (!canPost(context)) return false
        val strings = AppLanguage.wrap(context)
        val body = strings.getString(R.string.pull_back_body, usageText)
        val pageIntent = PendingIntent.getActivity(
            context,
            760_100,
            Intent(context, PullBackActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(PullBackActivity.EXTRA_APP_LABEL, appLabel)
                putExtra(PullBackActivity.EXTRA_USAGE_TEXT, usageText)
                putExtra(PullBackActivity.EXTRA_PACKAGE, packageName)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val snoozeIntent = PendingIntent.getBroadcast(
            context,
            760_101,
            Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_PULL_BACK_SNOOZE
                putExtra(NotificationActionReceiver.EXTRA_APP_LABEL, appLabel)
                putExtra(NotificationActionReceiver.EXTRA_PACKAGE, packageName)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_PULL_BACK)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(strings.getString(R.string.pull_back_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pageIntent)
            .addAction(
                NotificationCompat.Action(
                    0,
                    strings.getString(R.string.pull_back_open),
                    openAppIntent(context),
                ),
            )
            .addAction(
                NotificationCompat.Action(
                    0,
                    strings.getString(R.string.pull_back_snooze, PullBackGate.SNOOZE_MINUTES.toInt()),
                    snoozeIntent,
                ),
            )
        return notifyCompat(context, ID_USAGE, builder.build())
    }

    /**
     * v2.10 promise follow-up. Fifteen minutes after "snooze", if the same app
     * is still in front, the watch comes back once on the same high-priority
     * channel — this time without another snooze: open Moonbell, or put it down
     * (which silences the rest of the night's nudges).
     */
    fun showPromisePullBack(context: Context, appLabel: String, usageText: String): Boolean {
        if (!canPost(context)) return false
        val strings = AppLanguage.wrap(context)
        val body = strings.getString(
            R.string.pull_back_promise_body,
            PullBackGate.SNOOZE_MINUTES.toInt(),
            usageText,
        )
        val pageIntent = PendingIntent.getActivity(
            context,
            760_100,
            Intent(context, PullBackActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(PullBackActivity.EXTRA_APP_LABEL, appLabel)
                putExtra(PullBackActivity.EXTRA_USAGE_TEXT, usageText)
                putExtra(PullBackActivity.EXTRA_MODE, PullBackActivity.MODE_PROMISE)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val putDownIntent = PendingIntent.getBroadcast(
            context,
            760_102,
            Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_PROMISE_PUT_DOWN
                putExtra(NotificationActionReceiver.EXTRA_APP_LABEL, appLabel)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_PULL_BACK)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(strings.getString(R.string.pull_back_promise_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pageIntent)
            .addAction(
                NotificationCompat.Action(
                    0,
                    strings.getString(R.string.pull_back_open),
                    openAppIntent(context),
                ),
            )
            .addAction(
                NotificationCompat.Action(
                    0,
                    strings.getString(R.string.pull_back_put_down),
                    putDownIntent,
                ),
            )
        return notifyCompat(context, ID_USAGE, builder.build())
    }

    /** Quiet late-night pull-back: two exits, no sound, no vibration, no numbers. */
    fun showLateNightPullBack(context: Context): Boolean {
        if (!canPost(context)) return false
        val strings = AppLanguage.wrap(context)
        val body = strings.getString(R.string.late_night_body)
        val dismissIntent = PendingIntent.getBroadcast(
            context,
            765_000,
            Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_LATE_NIGHT_DISMISS
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_LATE_NIGHT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(strings.getString(R.string.late_night_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
            .addAction(
                NotificationCompat.Action(0, strings.getString(R.string.late_night_action_now), dismissIntent),
            )
            .addAction(
                NotificationCompat.Action(0, strings.getString(R.string.late_night_action_soon), dismissIntent),
            )
        return notifyCompat(context, ID_LATE_NIGHT, builder.build())
    }

    fun cancelLateNight(context: Context) {
        NotificationManagerCompat.from(context).cancel(ID_LATE_NIGHT)
    }

    /**
     * v2.11 warm-screen reminder: a quiet once-a-night shade note suggesting
     * the system eye comfort / night mode while it is off. One tap opens the
     * display settings (a direct activity pending intent — the standard way to
     * deep-link Settings from a notification); the second action clears it for
     * tonight.
     */
    fun showWarmScreen(context: Context): Boolean {
        if (!canPost(context)) return false
        val strings = AppLanguage.wrap(context)
        val text = strings.getString(R.string.warm_screen_text)
        // Route through our translucent activity: it opens display settings
        // with the same ACTION_SETTINGS fallback the pull-back page uses, so a
        // ROM that drops ACTION_DISPLAY_SETTINGS is not a dead tap.
        val openSettings = PendingIntent.getActivity(
            context,
            762_000,
            Intent(context, WarmSettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val skipIntent = PendingIntent.getBroadcast(
            context,
            762_001,
            Intent(context, NotificationActionReceiver::class.java)
                .setAction(NotificationActionReceiver.ACTION_WARM_SCREEN_SKIP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = base(context, CHANNEL_WARM_SCREEN)
            .setContentTitle(strings.getString(R.string.warm_screen_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .addAction(
                NotificationCompat.Action(
                    0,
                    strings.getString(R.string.pull_back_eye_action),
                    openSettings,
                ),
            )
            .addAction(
                NotificationCompat.Action(
                    0,
                    strings.getString(R.string.warm_screen_action_skip),
                    skipIntent,
                ),
            )
        return notifyCompat(context, ID_WARM, builder.build())
    }

    fun showBorrowGranted(context: Context, usedTonight: Int, usedThisWeek: Int) {
        if (!canPost(context)) return
        val strings = AppLanguage.wrap(context)
        val text = strings.getString(R.string.usage_borrow_granted, usedTonight, usedThisWeek)
        val builder = base(context, CHANNEL_USAGE)
            .setContentTitle(strings.getString(R.string.usage_borrow_granted_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
        notifyCompat(context, ID_USAGE, builder.build())
    }

    fun cancelUsage(context: Context) {
        NotificationManagerCompat.from(context).cancel(ID_USAGE)
    }

    fun cancelWarmScreen(context: Context) {
        NotificationManagerCompat.from(context).cancel(ID_WARM)
    }

    fun cancelEyeCare(context: Context) {
        NotificationManagerCompat.from(context).cancel(ID_EYE_CARE)
    }

    fun cancelAll(context: Context) {
        val manager = NotificationManagerCompat.from(context)
        WindDownProtocol.steps.forEach { spec -> manager.cancel(stepNotificationId(spec)) }
        manager.cancel(ID_USAGE)
        manager.cancel(ID_BEDTIME)
        manager.cancel(ID_CAPSULE)
        manager.cancel(ID_WARM)
        manager.cancel(ID_EYE_CARE)
    }

    /**
     * A stable, protocol-wide ID keeps repeated reminders for the same step
     * replaceable while preventing simultaneous steps from replacing each other.
     */
    fun stepNotificationId(spec: RitualStepSpec): Int =
        ID_STEP_BASE + WindDownProtocol.steps.indexOfFirst { it.key == spec.key }

    private fun base(context: Context, channel: String): NotificationCompat.Builder =
        NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setCategory(
                if (channel == CHANNEL_BEDTIME) NotificationCompat.CATEGORY_ALARM
                else NotificationCompat.CATEGORY_REMINDER,
            )
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(false)
            .setContentIntent(openAppIntent(context))

    private fun applyFullScreen(
        context: Context,
        builder: NotificationCompat.Builder,
        settings: MoonbellSettings,
        nightOf: LocalDate,
    ) {
        if (!settings.strictMode || !canUseFullScreen(context)) return
        val intent = Intent(context, BedtimeActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(BedtimeActivity.EXTRA_NIGHT_EPOCH_DAY, nightOf.toEpochDay())
        }
        val pending = PendingIntent.getActivity(
            context,
            800_000 + (nightOf.toEpochDay() % 10_000).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        builder.setFullScreenIntent(pending, true)
        builder.setContentIntent(pending)
    }

    private fun addAckAction(
        strings: Context,
        builder: NotificationCompat.Builder,
        nightOf: LocalDate,
    ) {
        builder.addAction(
            NotificationCompat.Action(
                0,
                strings.getString(R.string.notif_action_im_in_bed),
                ackIntent(strings, nightOf),
            ),
        )
        builder.addAction(
            NotificationCompat.Action(
                0,
                strings.getString(R.string.notif_action_open),
                openAppIntent(strings),
            ),
        )
    }

    private fun ackIntent(context: Context, nightOf: LocalDate): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_ACK
            putExtra(NotificationActionReceiver.EXTRA_NIGHT_EPOCH_DAY, nightOf.toEpochDay())
        }
        return PendingIntent.getBroadcast(
            context,
            700_000 + (nightOf.toEpochDay() % 10_000).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun phonePutAwayIntent(context: Context, notificationId: Int): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_PHONE_PUT_AWAY
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        return PendingIntent.getBroadcast(
            context,
            705_000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun usageReplyIntent(
        context: Context,
        reply: String,
        index: Int,
        appLabel: String,
    ): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_USAGE_REPLY
            putExtra(NotificationActionReceiver.EXTRA_USAGE_REPLY, reply)
            putExtra(NotificationActionReceiver.EXTRA_APP_LABEL, appLabel)
        }
        return PendingIntent.getBroadcast(
            context,
            750_000 + index,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun usageBorrowIntent(context: Context, appLabel: String): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_BORROW
            putExtra(NotificationActionReceiver.EXTRA_APP_LABEL, appLabel)
        }
        return PendingIntent.getBroadcast(
            context,
            755_001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openAppIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        2000,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun canUseFullScreen(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 34) return true
        val manager = context.getSystemService(NotificationManager::class.java)
        return manager.canUseFullScreenIntent()
    }

    private fun notifyCompat(context: Context, id: Int, notification: android.app.Notification): Boolean =
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
            true
        } catch (_: SecurityException) {
            // Notification permission revoked between checks — nothing to do.
            false
        }
}
