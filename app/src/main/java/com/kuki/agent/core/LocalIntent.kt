package com.kuki.agent.core

object LocalIntentParser {

    /** Returns a plan for obvious commands, or null if not understood locally. */
    fun parse(raw: String): BrainPlan? {
        val cmd = raw.trim().trimEnd('.', '!', '?')
        val lower = cmd.lowercase()

        // type X and send
        Regex("""(?i)^type\s+(.+?)\s+and\s+send$""").find(cmd)?.let {
            val text = it.groupValues[1].trim()
            return BrainPlan("Ready to send.", listOf(
                AikoAction("type", text = text),
                AikoAction("tap_text", text = "Send")
            ), Risk.EXTERNAL)
        }
        Regex("""(?i)^type\s+(.+)$""").find(cmd)?.let {
            return BrainPlan("Typing.", listOf(AikoAction("type", text = it.groupValues[1].trim())), Risk.SAFE)
        }
        Regex("""(?i)^(?:open|launch|start)\s+(.+)$""").find(cmd)?.let {
            val app = it.groupValues[1].trim().removeSuffix(" app")
            return BrainPlan("Opening $app.", listOf(AikoAction("open_app", name = app)), Risk.SAFE)
        }
        Regex("""(?i)^(.+?)\s+(?:kholo|khol do|open karo)$""").find(cmd)?.let {
            val app = it.groupValues[1].trim()
            return BrainPlan("Opening $app.", listOf(AikoAction("open_app", name = app)), Risk.SAFE)
        }
        Regex("""(?i)^(?:tap|click|press)\s+(?:on\s+)?(.+)$""").find(cmd)?.let {
            val label = it.groupValues[1].trim().trim('"', '\'')
            val actions = listOf(AikoAction("tap_text", text = label))
            return BrainPlan("Tapping $label.", actions, Safety.classify(actions, command = cmd))
        }
        return when {
            lower in setOf("scroll down", "neeche scroll karo", "scroll karo") ->
                BrainPlan("Scrolling down.", listOf(AikoAction("scroll", direction = "down")), Risk.SAFE)
            lower == "scroll up" || lower == "upar scroll karo" ->
                BrainPlan("Scrolling up.", listOf(AikoAction("scroll", direction = "up")), Risk.SAFE)
            lower in setOf("go back", "back", "wapas jao", "peeche jao") ->
                BrainPlan("Going back.", listOf(AikoAction("back")), Risk.SAFE)
            lower in setOf("go home", "home", "home jao", "ghar jao") ->
                BrainPlan("Going home.", listOf(AikoAction("home")), Risk.SAFE)
            lower in setOf("show notifications", "notifications", "notification dikhao") ->
                BrainPlan("Showing notifications.", listOf(AikoAction("notifications")), Risk.SAFE)
            lower in setOf("show recent apps", "recent apps", "recents") ->
                BrainPlan("Showing recent apps.", listOf(AikoAction("recents")), Risk.SAFE)
            lower == "send" || lower == "bhejo" || lower == "bhej do" ->
                BrainPlan("Ready to send.", listOf(AikoAction("tap_text", text = "Send")), Risk.EXTERNAL)
            lower.startsWith("delete") || lower.startsWith("remove") -> null // brain/confirm path only
            else -> null
        }
    }

    fun isChatQuestion(raw: String): Boolean {
        val l = raw.trim().lowercase()
        return l.startsWith("what") || l.startsWith("who") || l.startsWith("why") ||
            l.startsWith("how") || l.startsWith("when") || l.startsWith("tell me") ||
            l.contains("what can you do")
    }
}
