package com.kuki.agent.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class BrainResult {
    data class Plan(val plan: BrainPlan) : BrainResult()
    data class HttpError(val code: Int, val message: String) : BrainResult()
    data class Unreachable(val message: String) : BrainResult()
}

class BrainClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun health(endpoint: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url(endpoint.trimEnd('/') + "/api/health").get().build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (e: Exception) { false }
    }

    suspend fun agent(
        endpoint: String, apiKey: String?, commandId: String, message: String,
        screen: ScreenSnapshot?, storedKeyForScrub: String?
    ): BrainResult = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("command_id", commandId)
            put("message", message)
            put("session_id", "kuki-phone")
            if (screen != null) {
                put("screen", JSONObject().apply {
                    put("app", screen.appLabel)
                    put("package", screen.packageName)
                    put("elements", JSONArray().apply {
                        Scrub.screenElements(screen.elements, storedKeyForScrub)
                            .take(120).forEach { put(it.toJson()) }
                    })
                })
            }
        }
        val builder = Request.Builder()
            .url(endpoint.trimEnd('/') + "/api/agent")
            .post(body.toString().toRequestBody(jsonType))
        if (!apiKey.isNullOrBlank()) builder.header("x-api-key", apiKey)
        try {
            client.newCall(builder.build()).execute().use { resp ->
                val text = resp.body?.string() ?: ""
                if (!resp.isSuccessful) {
                    return@withContext BrainResult.HttpError(resp.code,
                        if (resp.code == 401) "Your API key was rejected."
                        else "Your brain answered with an error (${resp.code}).")
                }
                val o = try { JSONObject(text) } catch (e: Exception) {
                    return@withContext BrainResult.Unreachable("Your brain sent an unreadable reply.")
                }
                val confirmation = o.optJSONObject("confirmation")
                val expiresMs = confirmation?.optString("expires_at")?.let { parseIso(it) }
                BrainResult.Plan(BrainPlan(
                    reply = o.optString("reply").ifBlank { "Done." },
                    actions = AikoAction.parseList(o.optJSONArray("actions")),
                    risk = Risk.parse(o.optString("risk")),
                    provider = o.optString("provider").ifBlank { null },
                    confirmationToken = confirmation?.optString("token")?.ifBlank { null },
                    confirmationExpiresAtMs = expiresMs,
                    confirmationSummary = confirmation?.optString("summary")?.ifBlank { null }
                ))
            }
        } catch (e: IOException) {
            BrainResult.Unreachable("I can't reach your brain. Check your connection.")
        } catch (e: Exception) {
            BrainResult.Unreachable("I can't reach your brain. Check your connection.")
        }
    }

    /** Fire-and-forget confirmation outcome log; never blocks execution. */
    suspend fun confirmLog(endpoint: String, apiKey: String?, commandId: String,
                           token: String?, outcome: String,
                           actions: List<AikoAction>, expiresAtMs: Long?) {
        withContext(Dispatchers.IO) {
            try {
                val body = JSONObject().apply {
                    put("command_id", commandId)
                    token?.let { put("token", it) }
                    put("outcome", outcome)
                    put("actions", JSONArray().apply { actions.forEach { put(it.toJson()) } })
                    expiresAtMs?.let { put("expires_at", it) }
                }
                val builder = Request.Builder()
                    .url(endpoint.trimEnd('/') + "/api/agent/confirm")
                    .post(body.toString().toRequestBody(jsonType))
                if (!apiKey.isNullOrBlank()) builder.header("x-api-key", apiKey)
                client.newCall(builder.build()).execute().use { }
            } catch (e: Exception) { /* logging only */ }
        }
    }

    private fun parseIso(s: String): Long? {
        // Accept epoch ms or ISO-8601
        s.toLongOrNull()?.let { return it }
        return try {
            java.time.Instant.parse(s).toEpochMilli()
        } catch (e: Exception) {
            try {
                java.time.OffsetDateTime.parse(s).toInstant().toEpochMilli()
            } catch (e2: Exception) { null }
        }
    }
}
