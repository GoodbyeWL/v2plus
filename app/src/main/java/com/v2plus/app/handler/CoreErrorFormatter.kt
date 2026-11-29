package com.v2plus.app.handler

import android.content.Context
import com.google.gson.JsonParser
import com.v2plus.app.R

/**
 * Turns opaque Xray / JNI exceptions into short user-facing delay-test messages.
 */
object CoreErrorFormatter {

    fun formatDelayTestError(context: Context, throwable: Throwable): String {
        val message = throwable.message?.trim().orEmpty()
        if (message.isEmpty()) {
            return context.getString(
                R.string.connection_test_err_generic,
                throwable.javaClass.simpleName.ifBlank { "?" },
            )
        }

        extractJsonField(message)?.let {
            return context.getString(R.string.connection_test_err_remote, shorten(it))
        }

        return when {
            message.equals("context", ignoreCase = true) ||
                message.contains("context canceled", ignoreCase = true) ||
                message.contains("context cancelled", ignoreCase = true) ->
                context.getString(R.string.connection_test_err_interrupted)
            message.contains("deadline exceeded", ignoreCase = true) ||
                message.contains("i/o timeout", ignoreCase = true) ->
                context.getString(R.string.connection_test_err_timeout)
            message.contains("no running", ignoreCase = true) ||
                message.contains("not running", ignoreCase = true) ->
                context.getString(R.string.connection_test_err_core_not_running)
            message.contains("connection refused", ignoreCase = true) ->
                context.getString(R.string.connection_test_err_refused)
            message.contains("connection reset", ignoreCase = true) ->
                context.getString(R.string.connection_test_err_reset)
            else -> context.getString(R.string.connection_test_err_remote, shorten(message))
        }
    }

    /** Log-friendly; prefer [formatDelayTestError] with [Context] for UI. */
    fun formatDelayTestError(throwable: Throwable): String =
        throwable.message?.trim()?.let { shorten(it) }
            ?: throwable.javaClass.simpleName.ifBlank { "unknown error" }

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