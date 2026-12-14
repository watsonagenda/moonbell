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
        "notif_escalation_0_title",
        "notif_escalation_0_text",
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
    )

    @Test
    fun `nightly copy is paired across english and chinese`() {
        val english = readStrings(Path.of("src/main/res/values/strings.xml"))
        val chinese = readStrings(Path.of("src/main/res/values-zh-rCN/strings.xml"))

        assertEquals(english.keys, chinese.keys)
        nightlyKeys.forEach { key ->
            assertTrue("Missing English copy for $key", english.containsKey(key))
            assertTrue("Missing Chinese copy for $key", chinese.containsKey(key))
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
    fun `nightly copy does not name the foreground app`() {
        val english = readStrings(Path.of("src/main/res/values/strings.xml"))
        val chinese = readStrings(Path.of("src/main/res/values-zh-rCN/strings.xml"))
        val durationOnlyKeys = listOf(
            "usage_nudge_text",
            "pull_back_body",
            "pull_back_promise_body",
        )

        assertFalse(english.containsKey("notif_app_suffix"))
        assertFalse(chinese.containsKey("notif_app_suffix"))
        assertFalse(english.containsKey("borrow_current_app"))
        assertFalse(chinese.containsKey("borrow_current_app"))
        durationOnlyKeys.forEach { key ->
            listOf(english, chinese).forEach { strings ->
                assertFalse(
                    "Nightly surface $key must carry only one duration placeholder",
                    Regex("%\\d+\\$[sd]").findAll(strings.getValue(key)).count() != 1,
                )
            }
        }

        val notifications = Path.of("src/main/java/io/github/watsonagenda/moonbell/notify/MoonbellNotifications.kt")
            .toFile()
            .readText()
        assertFalse(notifications.contains("R.string.usage_nudge_text, appLabel"))
        assertFalse(notifications.contains("R.string.pull_back_body, appLabel"))
        assertFalse(notifications.contains("R.string.pull_back_promise_body, appLabel"))
    }

    @Test
    fun `harmony summary reports used minutes instead of remaining budget`() {
        val source = Path.of("../harmony/entry/src/main/ets/pages/Index.ets").toFile().readText()

        assertFalse(source.contains("this.nightlyBudget - this.borrowedTonight"))
        assertFalse(source.contains("this.weeklyBudget - this.borrowedThisWeek"))
        assertTrue(source.contains("this.borrowedTonight} ·"))
        assertTrue(source.contains("this.borrowedThisWeek} min this week"))
    }

    private fun readStrings(file: Path): Map<String, String> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file.toFile())
        val nodes = document.getElementsByTagName("string")
        return (0 until nodes.length).map { index ->
            val node = nodes.item(index) as Element
            node.getAttribute("name") to node.textContent.trim()
        }.toMap()
    }
}
