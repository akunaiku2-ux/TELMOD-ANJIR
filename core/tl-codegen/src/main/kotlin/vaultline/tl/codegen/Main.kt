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

/**
 * Emitter tabel skip struktural (Stage 7, M-7): untuk setiap constructor dalam closure
 * tipe payload utama (Message/User/Chat/Dialog/Peer/Updates/...), hasilkan spesifikasi
 * field ringkas yang ditafsirkan TlStructuralSkipper saat runtime.
 *
 * Encoding per field: [F<idx><bit2>]<kind>
 *  - F = kondisional: idx 0 = flags, 1 = flags2; bit ditulis dua digit (F003 = flags.3)
 *  - kind: i=int l=long d=double 1=int128 2=int256 s=string/bytes b=bool(boxed)
 *          f=flags word, x=boxed (dispatch menurut ctor), V=Vector<boxed>,
 *          v<prim>=Vector<primitif> (vi/vl/vd/v1/v2/vs)
 * Field bertipe `true` tidak memiliki representasi wire dan dilewati emitter.
 */
object SkipTableEmitter {

    private val rootTypes = setOf(
        "Message", "User", "Chat", "Dialog", "Peer", "ForumTopic",
        "Update", "Updates", "messages.Messages", "messages.Dialogs",
        "updates.ChannelDifference",
    )

    private val primitiveKinds = mapOf(
        "int" to "i", "long" to "l", "double" to "d",
        "int128" to "1", "int256" to "2",
        "string" to "s", "bytes" to "s", "bool" to "b", "#" to "f",
    )

    fun emit(all: List<TlCombinator>): String {
        val seeds = all.filter { !it.isFunction && it.resultType in rootTypes }.map { it.name }.toSet()
        val included = ClosureResolver.resolveClosure(all, seeds)
            .filter { !it.isFunction }
            .sortedBy { it.id }
        val builder = StringBuilder()
        builder.appendLine("package vaultline.tl.generated")
        builder.appendLine()
        builder.appendLine("/** Generated by :core:tl-codegen (Stage 7). Do not edit by hand. */")
        builder.appendLine("object TlSkipTable {")
        builder.appendLine("    val specsById: Map<Int, String> = mapOf(")
        for (c in included) {
            val hex = "0x${c.id.toUInt().toString(16).padStart(8, '0')}L.toInt()"
            builder.appendLine("        $hex to \"${specFor(c)}\",")
        }
        builder.appendLine("    )")
        builder.appendLine("}")
        return builder.toString()
    }

    fun specFor(c: TlCombinator): String {
        val out = StringBuilder()
        for (param in c.params) {
            val kind = kindFor(param.typeRaw) ?: continue
            if (param.flagBit != null) {
                val idx = if (param.flagsField == "flags2") 1 else 0
                out.append('F').append(idx).append(param.flagBit.toString().padStart(2, '0'))
            }
            out.append(kind)
        }
        return out.toString()
    }

    private fun kindFor(typeRaw: String): String? {
        val t = typeRaw.trim()
        if (t == "true") return null
        if ((t.startsWith("Vector<") || t.startsWith("vector<")) && t.endsWith(">")) {
            val inner = t.substringAfter('<').dropLast(1).trim()
            val prim = primitiveKinds[inner]
            return if (prim != null) "v$prim" else "V"
        }
        return primitiveKinds[t] ?: "x"
    }
}

/**
 * Gate kelengkapan BAB 7.3: setiap simbol wajib harus (a) ditemukan di skema
 * layer 237 bundled atau tabel constructor implisit MTProto, dan (b) ID-nya
 * ditemukan sebagai literal hex di kode TL hand-written. Simbol yang belum
 * diimplementasikan (daftar pending per-stage) dikecualikan dari cek (b)
 * saja; cek (a) selalu keras.
 */
object RequiredSymbolsGate {
    /**
     * Constructor implisit MTProto yang tidak dideklarasikan di berkas skema
     * bundled (mtproto.tl mebawa dua di antaranya sebagai komentar
     * "parsed manually"). ID dari spesifikasi MTProto, terverifikasi terhadap
     * konstanta hand-written di core/tl (MtprotoTl.kt).
     */
    val implicitConstructors: Map<String, Int> = mapOf(
        "msg_container" to 0x73f1f8dc,
        "gzip_packed" to 0x3072cfa1,
        "rpc_result" to 0xf35c6d01L.toInt(),
    )

    fun resolveIds(
        combinators: List<TlCombinator>,
        required: Set<String>,
    ): Pair<Map<String, Int>, List<String>> {
        val byName = combinators.associateBy { it.name }
        val ids = LinkedHashMap<String, Int>()
        val missing = ArrayList<String>()
        for (name in required) {
            val id = byName[name]?.id ?: implicitConstructors[name]
            if (id != null) {
                ids[name] = id
            } else {
                missing.add(name)
            }
        }
        return ids to missing.sorted()
    }

    fun findMissingInCode(
        ids: Map<String, Int>,
        pending: Set<String>,
        haystackLowercase: String,
    ): List<String> {
        val missing = ArrayList<String>()
        for ((name, id) in ids) {
            if (name in pending) continue
            val padded = "0x" + id.toUInt().toString(16).padStart(8, '0')
            val plain = "0x" + id.toUInt().toString(16)
            if (padded !in haystackLowercase && plain !in haystackLowercase) {
                missing.add(name)
            }
        }
        return missing.sorted()
    }
}

fun main(args: Array<String>) {
    require(args.size >= 3) {
        "Usage: tl-codegen <schemasDir> <requiredSymbolsFile> <outFile> [pendingSymbolsFile] [handWrittenDirsCsv]"
    }
    val schemasDir = File(args[0])
    val requiredFile = File(args[1])
    val outFile = File(args[2])
    val pendingFile = args.getOrNull(3)?.takeIf { it.isNotBlank() }?.let(::File)
    val handWrittenDirs = args.getOrNull(4)?.takeIf { it.isNotBlank() }
        ?.split(',')?.map { File(it.trim()) }.orEmpty()

    val parser = TlParser()
    val mtproto = parser.parse(File(schemasDir, "mtproto.tl").readText())
    val api = parser.parse(File(schemasDir, "telegram.tl").readText())
    val all = mtproto + api
    val required = requiredFile.readLines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    val pending = pendingFile?.takeIf { it.isFile }
        ?.readLines()?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet().orEmpty()

    // Gate BAB 7.3 (keras): simbol wajib wajib ada di skema 237 / implisit,
    // dan ID-nya wajib ditemukan di kode hand-written (kecuali pending).
    val (resolvedIds, missingFromSchema) = RequiredSymbolsGate.resolveIds(all, required)
    if (missingFromSchema.isNotEmpty()) {
        error("Required TL symbols absent from bundled layer-237 schema: $missingFromSchema")
    }
    if (handWrittenDirs.isNotEmpty()) {
        val haystack = StringBuilder()
        for (dir in handWrittenDirs) {
            dir.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .forEach { haystack.append(it.readText().lowercase()).append('\n') }
        }
        val missingInCode = RequiredSymbolsGate.findMissingInCode(resolvedIds, pending, haystack.toString())
        if (missingInCode.isNotEmpty()) {
            error(
                "Required TL constructor IDs not found in hand-written sources: $missingInCode " +
                    "(implement the symbol, or list it in required_pending.txt for its stage)",
            )
        }
        println("TlCodegen gate OK: ${resolvedIds.size} required symbols resolved; pending-exempt: ${pending.sorted()}")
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

    // Stage 7: tabel skip struktural untuk TlStructuralSkipper (:core:tl).
    val skipOutFile = args.getOrNull(5)?.takeIf { it.isNotBlank() }?.let(::File)
    if (skipOutFile != null) {
        skipOutFile.parentFile.mkdirs()
        skipOutFile.writeText(SkipTableEmitter.emit(all))
    }
}
