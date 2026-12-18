package com.kuki.agent.core

object Safety {
    private val destructiveWords = listOf(
        "delete", "remove", "uninstall", "pay", "purchase", "buy now", "checkout",
        "place order", "confirm order", "transfer", "send money", "reset", "erase",
        "format", "factory", "hatao", "mitao", "delete karo"
    )
    private val externalWords = listOf(
        "send", "post", "share", "call", "publish", "tweet", "reply", "forward",
        "submit", "upload", "bhejo", "bhej do", "call karo"
    )
    private val bankingPackages = listOf(
        "bank", "easypaisa", "jazzcash", "sadapay", "nayapay", "meezan", "hbl",
        "ubl", "mcb", "allied", "faysal", "wallet", "paypal", "binance"
    )

    fun isBankingPackage(pkg: String?): Boolean {
        val p = pkg?.lowercase() ?: return false
        return bankingPackages.any { p.contains(it) }
    }

    /** App-side risk ceiling: can upgrade, never downgrade. */
    fun classify(actions: List<AikoAction>, foregroundPackage: String? = null,
                 command: String = ""): Risk {
        var risk = Risk.SAFE
        if (isBankingPackage(foregroundPackage) && actions.any { it.type == "tap_text" || it.type == "tap" || it.type == "type" }) {
            risk = Risk.DESTRUCTIVE
        }
        val hasType = actions.any { it.type == "type" }
        for (a in actions) {
            if (a.type == "tap_text") {
                val label = (a.text ?: "").lowercase()
                if (destructiveWords.any { label.contains(it) }) risk = risk.max(Risk.DESTRUCTIVE)
                else if (externalWords.any { label == it || label.contains(it) }) risk = risk.max(Risk.EXTERNAL)
            }
        }
        if (hasType && actions.any { it.type == "tap_text" && isSendLabel(it.text) }) {
            risk = risk.max(Risk.EXTERNAL)
        }
        val cmd = command.lowercase()
        if (destructiveWords.any { cmd.contains(it) } && actions.isNotEmpty()) {
            risk = risk.max(Risk.DESTRUCTIVE)
        }
        return risk
    }

    fun isSendLabel(text: String?): Boolean {
        val t = text?.trim()?.lowercase() ?: return false
        return t == "send" || t.startsWith("send ") || t.contains("send message") ||
            t == "bhejo" || t == "bhej do"
    }

    fun isSendPlan(actions: List<AikoAction>): Boolean =
        actions.any { it.type == "tap_text" && isSendLabel(it.text) }

    /** Coordinate taps forbidden in non-safe plans. Returns cleaned plan or null if invalid. */
    fun validatePlan(actions: List<AikoAction>, risk: Risk): List<AikoAction> {
        val capped = actions.take(6)
        if (risk == Risk.SAFE) return capped
        return capped.filter { it.type != "tap" }
    }
}

object Scrub {
    private val keyLike = listOf(
        Regex("""sk-[A-Za-z0-9_\-]{8,}"""),
        Regex("""AIza[A-Za-z0-9_\-]{8,}"""),
        Regex("""eyJ[A-Za-z0-9_\-]+\.[A-Za-z0-9_\-]+\.[A-Za-z0-9_\-]+"""),
        Regex("""(?i)Bearer\s+[A-Za-z0-9._\-]{8,}"""),
        Regex("""\b[a-fA-F0-9]{32,}\b"""),
        Regex("""\b[A-Za-z0-9+/]{40,}={0,2}\b""")
    )

    fun containsKeyLike(text: String, storedKey: String?): Boolean {
        if (!storedKey.isNullOrBlank() && storedKey.length >= 6) {
            val norm = text.replace(Regex("\\s+"), "")
            val keyNorm = storedKey.replace(Regex("\\s+"), "")
            if (norm.contains(keyNorm, ignoreCase = true)) return true
        }
        return keyLike.any { it.containsMatchIn(text) }
    }

    fun scrubText(text: String, storedKey: String?): String {
        var out = text
        if (!storedKey.isNullOrBlank() && storedKey.length >= 6) {
            out = out.replace(storedKey, "[hidden]", ignoreCase = true)
        }
        for (re in keyLike) out = re.replace(out, "[hidden]")
        return out
    }

    fun screenElements(elements: List<ScreenElement>, storedKey: String?): List<ScreenElement> =
        elements.filterNot {
            containsKeyLike(it.text, storedKey) || containsKeyLike(it.desc, storedKey)
        }
}
