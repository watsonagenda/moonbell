package io.github.watsonagenda.moonbell

import java.nio.file.Path
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class NightlySurfaceCopyTest {

    private val nightlyKeys = listOf(
        "notif_bedtime_text",
        "notif_escalation_1_title",
        "notif_escalation_1_text",
        "notif_escalation_2_title",
        "notif_escalation_2_text",
        "notif_escalation_3_title",
        "notif_escalation_3_text",
        "usage_nudge_title",
        "usage_nudge_text",
        "pull_back_body",
        "pull_back_promise_title",
        "pull_back_promise_body",
        "usage_borrow_denied",
        "borrow_denied",
        "notification_channel_wind_down_quiet_desc",
        "notif_action_phone_put_away",
        "notif_step_reminder_text",
    )

    @Test
    fun `nightly copy is paired across english and chinese`() {
        val english = readStrings(Path.of("src/main/res/values/strings.xml"))
        val chinese = readStrings(Path.of("src/main/res/values-zh-rCN/strings.xml"))

        assertEquals(english.keys, chinese.keys)
        nightlyKeys.forEach { key ->
            assertTrue("Missing English copy for $key", english.containsKey(key))
            assertTrue("Missing Chinese copy for $key", chinese.containsKey(key))
            assertEquals(
                "Placeholder types and order differ for $key",
                placeholders(english.getValue(key)),
                placeholders(chinese.getValue(key)),
            )
        }
    }

    @Test
    fun `nightly copy avoids debt and shame language`() {
        val forbiddenPhrases = listOf(
            "borrowed from tomorrow",
            "pays for this",
            "Still scrolling?",
            "Bed. Now.",
            "每一分钟都是从明天借的",
            "买单",
            "还在刷？",
            "现在，去睡",
            "No budget left",
            "out of budget",
            "额度已用完",
        )

        readStrings(Path.of("src/main/res/values/strings.xml")).values.forEach { value ->
            forbiddenPhrases.forEach { phrase ->
                assertFalse("Forbidden phrase '$phrase' in English copy: $value", value.contains(phrase))
            }
        }
        readStrings(Path.of("src/main/res/values-zh-rCN/strings.xml")).values.forEach { value ->
            forbiddenPhrases.forEach { phrase ->
                assertFalse("Forbidden phrase '$phrase' in Chinese copy: $value", value.contains(phrase))
            }
        }
    }

    @Test
    fun `user visible reminders never call themselves alarms`() {
        val english = readStrings(Path.of("src/main/res/values/strings.xml"))
        val chinese = readStrings(Path.of("src/main/res/values-zh-rCN/strings.xml"))
        val alarmAllowedKeys = setOf(
            "settings_exact_alarm",
            "permission_fullscreen_prompt_title",
            "settings_fullscreen",
        )

        assertEquals(english.keys, chinese.keys)
        listOf(english, chinese).forEach { strings ->
            strings.forEach { (key, value) ->
                if (key in alarmAllowedKeys) return@forEach
                assertFalse("Forbidden alarm copy in $key: $value", Regex("\\balarms?\\b", RegexOption.IGNORE_CASE).containsMatchIn(value))
                assertFalse("Forbidden 闹钟 copy in $key: $value", value.contains("闹钟"))
            }
        }
    }

    @Test
    fun `reminder honesty copy is present on the first-run surface`() {
        val english = readStrings(Path.of("src/main/res/values/strings.xml"))
        val chinese = readStrings(Path.of("src/main/res/values-zh-rCN/strings.xml"))

        listOf(
            "onboarding_reassurance",
            "onboarding_exact_reminders_desc",
            "home_reminder_not_ready",
        ).forEach { key ->
            assertTrue("Missing English reminder copy for $key", english.containsKey(key))
            assertTrue("Missing Chinese reminder copy for $key", chinese.containsKey(key))
            assertEquals(
                "Placeholder types and order differ for $key",
                placeholders(english.getValue(key)),
                placeholders(chinese.getValue(key)),
            )
        }
        listOf(english, chinese).forEach { strings ->
            assertTrue(
                strings.getValue("onboarding_reassurance").contains("not wake", ignoreCase = true) ||
                    strings.getValue("onboarding_reassurance").contains("不会在早上叫醒"),
            )
        }
    }

    @Test
    fun `nightly copy does not name or aggregate the foreground app`() {
        val english = readStrings(Path.of("src/main/res/values/strings.xml"))
        val chinese = readStrings(Path.of("src/main/res/values-zh-rCN/strings.xml"))
        val durationOnlyKeys = listOf(
            "usage_nudge_text",
            "pull_back_body",
        )

        assertFalse(english.containsKey("notif_app_suffix"))
        assertFalse(chinese.containsKey("notif_app_suffix"))
        assertFalse(english.containsKey("borrow_current_app"))
        assertFalse(chinese.containsKey("borrow_current_app"))
        listOf("notif_escalation_0_title", "notif_escalation_0_text").forEach { key ->
            assertFalse(english.containsKey(key))
            assertFalse(chinese.containsKey(key))
        }
        durationOnlyKeys.forEach { key ->
            listOf(english, chinese).forEach { strings ->
                assertEquals(
                    "Nightly surface $key must carry only one duration placeholder",
                    listOf("%1\$s"),
                    placeholders(strings.getValue(key)),
                )
                listOf("watched apps", "受监督应用", "累计").forEach { phrase ->
                    assertFalse(
                        "Nightly surface $key must describe one app: $phrase",
                        strings.getValue(key).contains(phrase),
                    )
                }
            }
        }
        listOf(english, chinese).forEach { strings ->
            assertEquals(
                "Promise copy must format the snooze constant before the duration",
                listOf("%1\$d", "%2\$s"),
                placeholders(strings.getValue("pull_back_promise_body")),
            )
        }

        val notifications = Path.of("src/main/java/io/github/watsonagenda/moonbell/notify/MoonbellNotifications.kt")
            .toFile()
            .readText()
        assertFalse(notifications.contains("R.string.usage_nudge_text, appLabel"))
        assertFalse(notifications.contains("R.string.pull_back_body, appLabel"))
        assertFalse(notifications.contains("R.string.pull_back_promise_body, appLabel"))
        val normalizedNotifications = notifications.replace(Regex("\\s+"), " ")
        assertTrue(
            normalizedNotifications.contains(
                "R.string.pull_back_promise_body, " +
                    "PullBackGate.SNOOZE_MINUTES.toInt(), usageText",
            ),
        )
        assertTrue(notifications.contains("const val CHANNEL_WIND_DOWN_QUIET = \"wind_down_quiet\""))
        assertTrue(notifications.contains("NotificationManager.IMPORTANCE_LOW,"))
        assertTrue(notifications.contains("setSound(null, null)"))
        assertTrue(notifications.contains("spec.key == \"work_shutdown\""))
        assertTrue(notifications.contains("spec.key == \"phone_away\""))
        assertTrue(notifications.contains("R.string.notif_action_phone_put_away"))
    }

    @Test
    fun `tier three copy stays neutral and anchors the stop time to lights out`() {
        val english = readStrings(Path.of("src/main/res/values/strings.xml"))
        val chinese = readStrings(Path.of("src/main/res/values-zh-rCN/strings.xml"))
        val englishCopy = english.getValue("notif_escalation_3_title") +
            " " + english.getValue("notif_escalation_3_text")
        val chineseCopy = chinese.getValue("notif_escalation_3_title") +
            " " + chinese.getValue("notif_escalation_3_text")

        assertFalse(englishCopy.contains("Last", ignoreCase = true))
        assertTrue(englishCopy.contains("45 minutes after lights out"))
        assertFalse(chineseCopy.contains("最后"))
        assertTrue(chineseCopy.contains("熄灯 45 分钟后"))
    }

    @Test
    fun `borrow denial names both nightly and weekly limits`() {
        val english = readStrings(Path.of("src/main/res/values/strings.xml"))
        val chinese = readStrings(Path.of("src/main/res/values-zh-rCN/strings.xml"))

        listOf("usage_borrow_denied", "borrow_denied").forEach { key ->
            assertTrue(english.getValue(key).contains("tonight or this week"))
            assertTrue(chinese.getValue(key).contains("今晚或本周"))
        }
    }

    @Test
    fun `quiet ladder start and phone action copy stay concrete and neutral`() {
        val english = readStrings(Path.of("src/main/res/values/strings.xml"))
        val chinese = readStrings(Path.of("src/main/res/values-zh-rCN/strings.xml"))

        assertEquals(
            placeholders(english.getValue("notif_step_reminder_text")),
            placeholders(chinese.getValue("notif_step_reminder_text")),
        )
        assertEquals("Put it away", english.getValue("notif_action_phone_put_away"))
        assertEquals("放好了", chinese.getValue("notif_action_phone_put_away"))
        assertTrue(english.getValue("notification_channel_wind_down_quiet_desc").contains("silent"))
        assertTrue(chinese.getValue("notification_channel_wind_down_quiet_desc").contains("静默"))
    }

    @Test
    fun `harmony summary reports used minutes instead of remaining budget`() {
        val source = Path.of("../harmony/entry/src/main/ets/pages/Index.ets").toFile().readText()
        val normalized = source.replace(Regex("\\s+"), " ")

        assertFalse(source.contains("this.nightlyBudget - this.borrowedTonight"))
        assertFalse(source.contains("this.weeklyBudget - this.borrowedThisWeek"))
        assertFalse(source.contains("No budget left tonight or this week"))
        assertTrue(normalized.contains("The borrowing limit for tonight or this week has been reached"))
        assertTrue(normalized.contains("min used tonight ·"))
        assertTrue(normalized.contains("min used this week"))
    }

    private fun placeholders(value: String): List<String> =
        Regex("%\\d+\\$[sd]").findAll(value).map { it.value }.toList()

    private fun readStrings(file: Path): Map<String, String> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file.toFile())
        val nodes = document.getElementsByTagName("string")
        return (0 until nodes.length).map { index ->
            val node = nodes.item(index) as Element
            node.getAttribute("name") to node.textContent.trim()
        }.toMap()
    }
}
