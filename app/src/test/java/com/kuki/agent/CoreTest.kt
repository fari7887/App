package com.kuki.agent

import com.kuki.agent.core.AikoAction
import com.kuki.agent.core.LocalIntentParser
import com.kuki.agent.core.Risk
import com.kuki.agent.core.Safety
import com.kuki.agent.core.ScreenElement
import com.kuki.agent.core.Scrub
import com.kuki.agent.core.SettingsStore
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {

    @Test fun localOpenEnglish() {
        val plan = LocalIntentParser.parse("Open WhatsApp")!!
        assertEquals("open_app", plan.actions[0].type)
        assertEquals("WhatsApp", plan.actions[0].name)
        assertEquals(Risk.SAFE, plan.risk)
    }

    @Test fun localOpenRomanUrdu() {
        val plan = LocalIntentParser.parse("WhatsApp kholo")!!
        assertEquals("open_app", plan.actions[0].type)
    }

    @Test fun localTypeAndSendIsExternal() {
        val plan = LocalIntentParser.parse("Type Assalamualaikum and send")!!
        assertEquals(Risk.EXTERNAL, plan.risk)
        assertEquals(2, plan.actions.size)
        assertTrue(Safety.isSendPlan(plan.actions))
    }

    @Test fun localTypeAloneIsSafe() {
        val plan = LocalIntentParser.parse("Type lofi beats")!!
        assertEquals(Risk.SAFE, plan.risk)
        assertEquals(1, plan.actions.size)
    }

    @Test fun localScrollBackHome() {
        assertEquals("scroll", LocalIntentParser.parse("Scroll down")!!.actions[0].type)
        assertEquals("back", LocalIntentParser.parse("Go back")!!.actions[0].type)
        assertEquals("home", LocalIntentParser.parse("Go home")!!.actions[0].type)
        assertEquals("notifications",
            LocalIntentParser.parse("Show notifications")!!.actions[0].type)
        assertEquals("recents",
            LocalIntentParser.parse("Show recent apps")!!.actions[0].type)
    }

    @Test fun localDeleteNotParsed() {
        assertNull(LocalIntentParser.parse("Delete this chat"))
    }

    @Test fun safetyUpgradesSendTap() {
        val actions = listOf(AikoAction("tap_text", text = "Send"))
        assertEquals(Risk.EXTERNAL, Safety.classify(actions))
    }

    @Test fun safetyUpgradesDeleteTap() {
        val actions = listOf(AikoAction("tap_text", text = "Delete chat"))
        assertEquals(Risk.DESTRUCTIVE, Safety.classify(actions))
    }

    @Test fun safetyBankingPackage() {
        val actions = listOf(AikoAction("tap_text", text = "Continue"))
        assertEquals(Risk.DESTRUCTIVE,
            Safety.classify(actions, foregroundPackage = "com.jazzcash.app"))
    }

    @Test fun coordinateTapStrippedFromExternal() {
        val actions = listOf(AikoAction("tap", x = 10, y = 10),
            AikoAction("tap_text", text = "Send"))
        val cleaned = Safety.validatePlan(actions, Risk.EXTERNAL)
        assertEquals(1, cleaned.size)
        assertEquals("tap_text", cleaned[0].type)
    }

    @Test fun planCappedAtSixAndUnknownDropped() {
        val arr = JSONArray()
        repeat(9) { arr.put(JSONObject().put("type", "scroll").put("direction", "down")) }
        arr.put(JSONObject().put("type", "shell").put("text", "rm -rf"))
        val parsed = AikoAction.parseList(arr)
        assertEquals(6, parsed.size)
        assertTrue(parsed.all { it.type == "scroll" })
    }

    @Test fun scrubDropsKeyElement() {
        val key = "my-secret-key-123456"
        val elements = listOf(
            ScreenElement("Hello", "", true, false, 0, 0, 10, 10),
            ScreenElement("key is $key", "", false, false, 0, 0, 10, 10),
            ScreenElement("sk-abcdefgh12345678", "", false, false, 0, 0, 10, 10)
        )
        val cleaned = Scrub.screenElements(elements, key)
        assertEquals(1, cleaned.size)
        assertEquals("Hello", cleaned[0].text)
    }

    @Test fun scrubTextHidesKey() {
        val out = Scrub.scrubText("the key abcdefgh12345678 was shown", "abcdefgh12345678")
        assertFalse(out.contains("abcdefgh12345678"))
    }

    @Test fun endpointValidation() {
        assertTrue(SettingsStore.validEndpoint("https://anime-world-api-ten.vercel.app"))
        assertTrue(SettingsStore.validEndpoint("http://localhost:3000"))
        assertFalse(SettingsStore.validEndpoint("http://example.com"))
        assertFalse(SettingsStore.validEndpoint("not a url"))
    }

    @Test fun riskMaxNeverDowngrades() {
        assertEquals(Risk.DESTRUCTIVE, Risk.SAFE.max(Risk.DESTRUCTIVE))
        assertEquals(Risk.EXTERNAL, Risk.EXTERNAL.max(Risk.SAFE))
    }
}
