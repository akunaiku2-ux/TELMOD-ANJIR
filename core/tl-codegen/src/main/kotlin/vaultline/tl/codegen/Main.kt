/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.tl.codegen

/**
 * CLI generator skema TL: nge-parse mtproto.tl & telegram.tl, itung CRC32 buat simbol tanpa ID hex, nyari closure dependensi yang dibutuhin, lalu nulis peta ID ke TlSchemaIndex.
 */

import java.io.File
import java.util.zip.CRC32

data class TlParam(
    val name: String,
    val typeRaw: String,
    val flagsField: String? = null,
    val flagBit: Int? = null,
)

data class TlCombinator(
    val name: String,
    val id: Int,
    val isFunction: Boolean,
    val typeParams: List<String>,
    val params: List<TlParam>,
    val resultType: String,
)

class TlParser {
    private val lineRegex = Regex(
        """^([a-zA-Z_][a-zA-Z0-9_.]*)(?:#([0-9a-fA-F]{1,8}))?\s*(.*?)\s*=\s*([^;]+);$""",
    )
    private val flagRegex = Regex("""^([a-zA-Z0-9_]+)\.(\d+)\?(.+)$""")

    fun parse(content: String, defaultSectionIsFunction: Boolean = false): List<TlCombinator> {
        var isFunction = defaultSectionIsFunction
        val result = ArrayList<TlCombinator>()
        for (rawLine in content.lineSequence()) {
            val line = rawLine.substringBefore("//").trim()
            if (line.isEmpty()) continue
            if (line == "---functions---") {
                isFunction = true
                continue
            }
            if (line == "---types---") {
                isFunction = false
                continue
            }
            if (line.startsWith("vector ") || line.contains(" ? = ")) continue
            val match = lineRegex.matchEntire(line) ?: continue
            val name = match.groupValues[1]
            val idHex = match.groupValues[2]
            val paramsRaw = match.groupValues[3].trim()
            val resultType = match.groupValues[4].trim()

            val typeParams = ArrayList<String>()
            val params = ArrayList<TlParam>()
            if (paramsRaw.isNotEmpty()) {
                for (token in paramsRaw.split(Regex("""\s+"""))) {
                    if (token.startsWith("{") && token.endsWith("}")) {
                        typeParams.add(token.removeSurrounding("{", "}"))
                        continue
                    }
                    val colon = token.indexOf(':')
                    if (colon <= 0) continue
                    val pName = token.substring(0, colon)
                    val pType = token.substring(colon + 1)
                    val fMatch = flagRegex.matchEntire(pType)
                    if (fMatch != null) {
                        params.add(
                            TlParam(
                                name = pName,
                                typeRaw = fMatch.groupValues[3],
                                flagsField = fMatch.groupValues[1],
                                flagBit = fMatch.groupValues[2].toInt(),
                            ),
                        )
                    } else {
                        params.add(TlParam(name = pName, typeRaw = pType))
                    }
                }
            }

            val id = if (idHex.isNotEmpty()) {
                idHex.toLong(16).toInt()
            } else {
                computeCrc32(line)
            }
            result.add(TlCombinator(name, id, isFunction, typeParams, params, resultType))
        }
        return result
    }

    fun computeCrc32(declaration: String): Int {
        val noId = declaration.replace(Regex("""#[0-9a-fA-F]{1,8}"""), "")
        val noSemi = noId.replace(";", "")
        val noTrueFlags = noSemi.replace(Regex("""[a-zA-Z0-9_]+:\w+\.\d+\?true"""), "")
        val normalized = noTrueFlags
            .replace("<", " ")
            .replace(">", " ")
            .replace("{", "")
            .replace("}", "")
            .replace(Regex("""\bbytes\b"""), "string")
            .replace(Regex("""\s+"""), " ")
            .trim()
        val crc = CRC32()
        crc.update(normalized.toByteArray(Charsets.UTF_8))
        return crc.value.toInt()
    }
}

object ClosureResolver {
    private val builtinTypes = setOf(
        "int", "long", "double", "string", "bytes", "int128", "int256",
        "Bool", "true", "Type", "X", "!X", "#",
    )

    fun extractBaseType(typeRaw: String): String? {
        val t = typeRaw.trim()
        if (t in builtinTypes) return null
        if (t.startsWith("Vector<") && t.endsWith(">")) {
            return extractBaseType(t.removePrefix("Vector<").removeSuffix(">"))
        }
        if (t.startsWith("vector<") && t.endsWith(">")) {
            return extractBaseType(t.removePrefix("vector<").removeSuffix(">"))
        }
        return t
    }

    fun validateRequired(combinators: List<TlCombinator>, required: Set<String>): List<String> {
        val byName = combinators.map { it.name }.toSet()
        return required.filter { it !in byName }.sorted()
    }

    fun resolveClosure(combinators: List<TlCombinator>, requiredNames: Set<String>): List<TlCombinator> {
        val byName = combinators.associateBy { it.name }
        val byResult = combinators.filter { !it.isFunction }.groupBy { it.resultType }
        val visitedTypes = HashSet<String>()
        val included = LinkedHashMap<String, TlCombinator>()
        val queue = ArrayDeque<String>()

        fun enqueueCombinator(c: TlCombinator) {
            if (included.containsKey("${c.isFunction}:${c.name}")) return
            included["${c.isFunction}:${c.name}"] = c
            for (p in c.params) {
                extractBaseType(p.typeRaw)?.let { if (visitedTypes.add(it)) queue.add(it) }
            }
            extractBaseType(c.resultType)?.let { if (visitedTypes.add(it)) queue.add(it) }
        }

        for (name in requiredNames) {
            val c = byName[name]
            if (c != null) enqueueCombinator(c)
        }

        while (queue.isNotEmpty()) {
            val typeName = queue.removeFirst()
            byResult[typeName]?.forEach { enqueueCombinator(it) }
        }
        return included.values.sortedWith(compareBy({ it.isFunction }, { it.name }))
    }
}

fun main(args: Array<String>) {
    require(args.size >= 3) { "Usage: tl-codegen <schemasDir> <requiredSymbolsFile> <outFile>" }
    val schemasDir = File(args[0])
    val requiredFile = File(args[1])
    val outFile = File(args[2])

    val parser = TlParser()
    val mtproto = parser.parse(File(schemasDir, "mtproto.tl").readText())
    val api = parser.parse(File(schemasDir, "telegram.tl").readText())
    val all = mtproto + api
    val required = requiredFile.readLines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    val missing = ClosureResolver.validateRequired(all, required)
    if (missing.isNotEmpty()) {
        error("Missing required TL symbols: $missing")
    }
    val closure = ClosureResolver.resolveClosure(all, required)
    val builder = StringBuilder()
    builder.appendLine("package vaultline.tl.generated")
    builder.appendLine()
    builder.appendLine("object TlSchemaIndex {")
    builder.appendLine("    const val COMBINATOR_COUNT: Int = ${closure.size}")
    builder.appendLine("    val idsByName: Map<String, Int> = mapOf(")
    for (c in closure) {
        val hex = "0x${c.id.toUInt().toString(16).padStart(8, '0')}L.toInt()"
        builder.appendLine("        \"${c.name}\" to $hex,")
    }
    builder.appendLine("    )")
    builder.appendLine("}")
    outFile.parentFile.mkdirs()
    outFile.writeText(builder.toString())
}
