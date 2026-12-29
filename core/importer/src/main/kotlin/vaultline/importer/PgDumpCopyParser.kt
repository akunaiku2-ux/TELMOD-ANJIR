/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.importer

/**
 * Parser streaming buat plain pg_dump (COPY FROM stdin & INSERT) yang langsung nolak format biner PGDMP, jagain limit baris 64 MiB, terus ngedekode escape/octal/hex dan bytea tanpa bikin RAM meledak.
 */

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

sealed interface DumpEvent {
    data class Row(val table: String, val columns: List<String>, val values: List<String?>) : DumpEvent
}

object PgDumpCopyParser {
    const val MAX_LINE_BYTES: Int = 64 * 1024 * 1024
    private val copyHeaderRegex = Regex("""^COPY\s+(?:[a-zA-Z0-9_"]+\.)?"?([a-zA-Z0-9_]+)"?\s*\(([^)]+)\)\s+FROM\s+stdin;$""")
    private val insertRegex = Regex("""^INSERT\s+INTO\s+(?:[a-zA-Z0-9_"]+\.)?"?([a-zA-Z0-9_]+)"?\s*\(([^)]+)\)\s+VALUES\s*\((.+)\);$""")

    fun parseStream(input: InputStream, onRow: (DumpEvent.Row) -> Unit): String {
        val reader = BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8), 64 * 1024)
        var activeTable: String? = null
        var activeColumns: List<String> = emptyList()
        var sawCopy = false
        var sawInsert = false

        while (true) {
            val line = reader.readLine() ?: break
            if (line.length > MAX_LINE_BYTES) {
                error("Dump line exceeds 64 MiB safety limit")
            }
            if (activeTable != null) {
                if (line == "\\.") {
                    activeTable = null
                    activeColumns = emptyList()
                    continue
                }
                val fields = line.split('\t').map { decodeCopyField(it) }
                if (fields.size != activeColumns.size) {
                    error("COPY column mismatch in $activeTable: expected ${activeColumns.size}, got ${fields.size}")
                }
                onRow(DumpEvent.Row(activeTable, activeColumns, fields))
                continue
            }
            if (line.startsWith("PGDMP")) {
                error("Binary pg_dump (-Fc/-Ft) is not supported. Re-export using: pg_dump --format=plain --no-owner --no-privileges")
            }
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("--")) continue
            val copyMatch = copyHeaderRegex.matchEntire(trimmed)
            if (copyMatch != null) {
                sawCopy = true
                activeTable = copyMatch.groupValues[1].lowercase()
                activeColumns = copyMatch.groupValues[2].split(',').map { it.trim().trim('"').lowercase() }
                continue
            }
            val insMatch = insertRegex.matchEntire(trimmed)
            if (insMatch != null) {
                sawInsert = true
                val table = insMatch.groupValues[1].lowercase()
                val cols = insMatch.groupValues[2].split(',').map { it.trim().trim('"').lowercase() }
                val vals = parseSqlValues(insMatch.groupValues[3])
                if (vals.size == cols.size) {
                    onRow(DumpEvent.Row(table, cols, vals))
                }
            }
        }
        if (activeTable != null) {
            error("Truncated COPY block for table $activeTable (missing \\. terminator)")
        }
        return when {
            sawCopy && sawInsert -> "pg_dump_plain_mixed"
            sawCopy -> "pg_dump_copy"
            sawInsert -> "pg_dump_insert"
            else -> "pg_dump_plain"
        }
    }

    fun decodeCopyField(raw: String): String? {
        if (raw == "\\N") return null
        if (!raw.contains('\\')) return raw
        val sb = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '\\' && i + 1 < raw.length) {
                val next = raw[i + 1]
                when (next) {
                    'b' -> { sb.append('\b'); i += 2 }
                    'f' -> { sb.append('\u000C'); i += 2 }
                    'n' -> { sb.append('\n'); i += 2 }
                    'r' -> { sb.append('\r'); i += 2 }
                    't' -> { sb.append('\t'); i += 2 }
                    'v' -> { sb.append('\u000B'); i += 2 }
                    '\\' -> { sb.append('\\'); i += 2 }
                    'x' -> {
                        if (i + 3 < raw.length) {
                            val byteVal = raw.substring(i + 2, i + 4).toIntOrNull(16)
                            if (byteVal != null) {
                                sb.append(byteVal.toChar())
                                i += 4
                                continue
                            }
                        }
                        sb.append("\\x")
                        i += 2
                    }
                    in '0'..'7' -> {
                        val end = (i + 4).coerceAtMost(raw.length)
                        val oct = raw.substring(i + 1, end).takeWhile { it in '0'..'7' }
                        if (oct.isNotEmpty()) {
                            sb.append(oct.toInt(8).toChar())
                            i += 1 + oct.length
                        } else {
                            sb.append(next)
                            i += 2
                        }
                    }
                    else -> { sb.append(next); i += 2 }
                }
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    fun decodeBytea(raw: String?): ByteArray? {
        if (raw.isNullOrEmpty()) return null
        val hex = when {
            raw.startsWith("\\x") -> raw.substring(2)
            raw.startsWith("\\\\x") -> raw.substring(3)
            else -> return null
        }
        if (hex.length % 2 != 0) return null
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val b = hex.substring(i * 2, i * 2 + 2).toIntOrNull(16) ?: return null
            out[i] = b.toByte()
        }
        return out
    }

    private fun parseSqlValues(raw: String): List<String?> {
        val out = ArrayList<String?>()
        val cur = StringBuilder()
        var inQuote = false
        var quoted = false
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (inQuote) {
                if (ch == '\'' && i + 1 < raw.length && raw[i + 1] == '\'') {
                    cur.append('\'')
                    i += 2
                } else if (ch == '\'') {
                    inQuote = false
                    i++
                } else {
                    cur.append(ch)
                    i++
                }
            } else {
                when (ch) {
                    '\'' -> { inQuote = true; quoted = true; i++ }
                    ',' -> {
                        val token = cur.toString().trim()
                        out.add(if (!quoted && token.equals("NULL", ignoreCase = true)) null else if (quoted) cur.toString() else token)
                        cur.clear()
                        quoted = false
                        i++
                    }
                    else -> { cur.append(ch); i++ }
                }
            }
        }
        val tail = cur.toString().trim()
        out.add(if (!quoted && tail.equals("NULL", ignoreCase = true)) null else if (quoted) cur.toString() else tail)
        return out
    }

    fun parseCsvLine(line: String): List<String> {
        val out = ArrayList<String>()
        val cur = StringBuilder()
        var inQuote = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (inQuote) {
                if (ch == '"' && i + 1 < line.length && line[i + 1] == '"') {
                    cur.append('"')
                    i += 2
                } else if (ch == '"') {
                    inQuote = false
                    i++
                } else {
                    cur.append(ch)
                    i++
                }
            } else {
                when (ch) {
                    '"' -> { inQuote = true; i++ }
                    ',' -> { out.add(cur.toString()); cur.clear(); i++ }
                    else -> { cur.append(ch); i++ }
                }
            }
        }
        out.add(cur.toString())
        return out
    }
}
