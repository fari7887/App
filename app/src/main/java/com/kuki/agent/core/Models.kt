package com.kuki.agent.core

import org.json.JSONArray
import org.json.JSONObject

enum class Risk { SAFE, EXTERNAL, DESTRUCTIVE;
    fun max(other: Risk): Risk = if (ordinal >= other.ordinal) this else other
    companion object {
        fun parse(s: String?): Risk = when (s?.lowercase()) {
            "external" -> EXTERNAL
            "destructive" -> DESTRUCTIVE
            else -> SAFE
        }
    }
}

data class AikoAction(
    val type: String,
    val name: String? = null,
    val text: String? = null,
    val direction: String? = null,
    val x: Int? = null,
    val y: Int? = null,
    val ms: Long? = null
) {
    fun describe(): String = when (type) {
        "open_app" -> "Open ${name ?: "app"}"
        "tap_text" -> "Tap '${text ?: ""}'"
        "tap" -> "Tap at ($x, $y)"
        "type" -> "Type '${text ?: ""}'"
        "scroll" -> "Scroll ${direction ?: "down"}"
        "back" -> "Go back"
        "home" -> "Go home"
        "recents" -> "Show recent apps"
        "notifications" -> "Show notifications"
        "wait" -> "Wait ${ms ?: 0} ms"
        else -> type
    }
    fun toJson(): JSONObject = JSONObject().apply {
        put("type", type)
        name?.let { put("name", it) }
        text?.let { put("text", it) }
        direction?.let { put("direction", it) }
        x?.let { put("x", it) }
        y?.let { put("y", it) }
        ms?.let { put("ms", it) }
    }
    companion object {
        val ALLOWED = setOf("open_app","tap_text","tap","type","scroll","back","home","recents","notifications","wait")
        fun fromJson(o: JSONObject): AikoAction? {
            val type = o.optString("type").trim()
            if (type !in ALLOWED) return null
            return AikoAction(
                type = type,
                name = o.optString("name").ifBlank { o.optString("app") }.ifBlank { null },
                text = if (o.has("text")) o.optString("text") else null,
                direction = o.optString("direction").ifBlank { null },
                x = if (o.has("x")) o.optInt("x") else null,
                y = if (o.has("y")) o.optInt("y") else null,
                ms = if (o.has("ms")) o.optLong("ms").coerceIn(0, 5000) else null
            )
        }
        fun parseList(arr: JSONArray?): List<AikoAction> {
            if (arr == null) return emptyList()
            val out = mutableListOf<AikoAction>()
            for (i in 0 until minOf(arr.length(), 6)) {
                arr.optJSONObject(i)?.let { fromJson(it)?.let(out::add) }
            }
            return out
        }
    }
}

data class ScreenElement(
    val text: String,
    val desc: String,
    val clickable: Boolean,
    val editable: Boolean,
    val left: Int, val top: Int, val right: Int, val bottom: Int
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("text", text); put("desc", desc)
        put("clickable", clickable); put("editable", editable)
        put("bounds", JSONObject().apply {
            put("left", left); put("top", top); put("right", right); put("bottom", bottom)
        })
    }
}

data class ScreenSnapshot(
    val appLabel: String,
    val packageName: String,
    val elements: List<ScreenElement>,
    val conversationTitle: String? = null,
    val secureOrEmpty: Boolean = false
)

data class BrainPlan(
    val reply: String,
    val actions: List<AikoAction>,
    val risk: Risk,
    val provider: String? = null,
    val confirmationToken: String? = null,
    val confirmationExpiresAtMs: Long? = null,
    val confirmationSummary: String? = null
)

data class JournalEntry(
    val index: Int,
    val action: String,
    val ok: Boolean,
    val detail: String = "",
    val atMs: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("index", index); put("action", action); put("ok", ok)
        put("detail", detail); put("at", atMs)
    }
    companion object {
        fun listToJson(list: List<JournalEntry>): String =
            JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()
        fun listFromJson(s: String): List<JournalEntry> {
            return try {
                val arr = JSONArray(s); val out = mutableListOf<JournalEntry>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    out.add(JournalEntry(o.optInt("index"), o.optString("action"),
                        o.optBoolean("ok"), o.optString("detail"), o.optLong("at")))
                }
                out
            } catch (e: Exception) { emptyList() }
        }
        fun actionsToJson(list: List<AikoAction>): String =
            JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()
    }
}
