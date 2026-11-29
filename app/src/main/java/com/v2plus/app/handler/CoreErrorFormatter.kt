package com.v2plus.app.handler

import com.google.gson.JsonParser

/**
 * Turns opaque Xray / JNI exceptions into short user-facing delay-test messages.
 */
object CoreErrorFormatter {

    fun formatDelayTestError(throwable: Throwable): String {
        val message = throwable.message?.trim().orEmpty()
        if (message.isEmpty()) {
            return throwable.javaClass.simpleName.ifBlank { "unknown error" }
        }

        extractJsonField(message)?.let { return shorten(it) }

        return when {
            message.contains("deadline exceeded", ignoreCase = true) ->
                "timeout: probe URL did not respond in time"
            message.contains("context canceled", ignoreCase = true) ||
                message.contains("context cancelled", ignoreCase = true) ->
                "connection test was interrupted"
            message.contains("no running", ignoreCase = true) ->
                "VPN core is not running"
            else -> shorten(message)
        }
    }

    private fun extractJsonField(message: String): String? {
        if (!message.startsWith("{") && !message.contains("\":")) return null
        return try {
            val json = if (message.startsWith("{")) {
                JsonParser.parseString(message).asJsonObject
            } else {
                val start = message.indexOf('{')
                val end = message.lastIndexOf('}')
                if (start < 0 || end <= start) return null
                JsonParser.parseString(message.substring(start, end + 1)).asJsonObject
            }
            listOf("msg", "message", "error", "reason", "desc", "description")
                .asSequence()
                .mapNotNull { key -> json.get(key)?.takeIf { !it.isJsonNull }?.asString?.trim() }
                .firstOrNull { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    private fun shorten(text: String): String {
        val line = text.lineSequence().firstOrNull().orEmpty().trim()
        return if (line.length <= 160) line else line.take(157) + "..."
    }
}