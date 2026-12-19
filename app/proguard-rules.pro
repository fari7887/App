# Aiko release (R8) keep rules
# Room: generated database/DAO implementations are looked up by name
-keep class com.kuki.agent.core.AikoDatabase { *; }
-keep class com.kuki.agent.core.AikoDatabase_Impl { *; }
-keep class com.kuki.agent.core.HistoryDao_Impl { *; }
-keep class com.kuki.agent.core.HistoryEntry { *; }
# Accessibility + system components referenced from manifest
-keep class com.kuki.agent.control.AikoAccessibilityService { *; }
-keep class com.kuki.agent.system.** { *; }
-keep class com.kuki.agent.AikoApp { *; }
-keep class com.kuki.agent.MainActivity { *; }
# Tink / OkHttp ship consumer rules; keep signatures for TLS
-keepattributes Signature, InnerClasses, EnclosingMethod
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
