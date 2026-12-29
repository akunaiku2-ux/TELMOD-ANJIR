/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.model

/**
 * Penyensor log berbasis regex biar token bot, key hex panjang, URI PostgreSQL, nomor HP, sama token loopback stream nggak bocor ke diagnostics atau clipboard, sekalian helper maskPhone dan previewToken.
 */

object Redactor {
    private val BOT_TOKEN = Regex("""\b\d{6,14}:[A-Za-z0-9_-]{20,}\b""")
    private val HEX_KEY_32 = Regex("""\b[0-9a-fA-F]{32,}\b""")
    private val PHONE = Regex("""(?<!\d)\+?\d{7,15}(?!\d)""")
    private val PG_URI = Regex("""(?i)\bpostgres(?:ql)?://[^\s"'<>]+""")
    private val STREAM_URL_TOKEN = Regex("""(http://127\.0\.0\.1:\d+/)[0-9a-fA-F]{16,}(/)""")
    private val KV_SECRET = Regex(
        """(?i)(api_hash|password|otp|token|secret|auth_key|passphrase)\s*[:=]\s*["']?[^\s"',;}]+["']?""",
    )

    fun redact(input: String): String {
        if (input.isEmpty()) return input
        var out = input
        out = PG_URI.replace(out, "postgresql://[REDACTED]")
        out = STREAM_URL_TOKEN.replace(out, "$1[REDACTED_TOKEN]$2")
        out = BOT_TOKEN.replace(out, "[REDACTED_BOT_TOKEN]")
        out = KV_SECRET.replace(out) { m -> "${m.groupValues[1]}=[REDACTED]" }
        out = HEX_KEY_32.replace(out, "[REDACTED_HEX]")
        out = PHONE.replace(out, "[REDACTED_PHONE]")
        return out
    }

    fun maskPhone(phone: String): String {
        val digits = phone.filter { it.isDigit() || it == '+' }
        if (digits.length <= 4) return "****"
        return digits.take(3) + "•".repeat((digits.length - 5).coerceAtLeast(2)) + digits.takeLast(2)
    }

    fun previewToken(token: String): String {
        if (token.length <= 6) return "••••"
        return "${token.take(3)}…${token.takeLast(3)}"
    }
}
