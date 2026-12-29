/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.importer

/**
 * Klien PostgreSQL wire v3.0 pure-Kotlin lewat TLS/SNI lengkap sama auth SCRAM-SHA-256/MD5/cleartext; dia narik data lewat BEGIN READ ONLY + COPY TO STDOUT ke file temp terus langsung bersihin password di finally.
 */

import androidx.sqlite.SQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vaultline.db.SecretSealer
import vaultline.model.ImportReport
import vaultline.model.Redactor
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

data class PgConnectionParams(
    val host: String,
    val port: Int,
    val database: String,
    val username: String,
    val password: CharArray,
    val sslMode: String,
    val schemaOverride: String?,
    val options: String?,
) {
    fun clearPassword() {
        password.fill('\u0000')
    }

    override fun toString(): String = "PgConnectionParams(host=$host, port=$port, database=$database, sslMode=$sslMode)"

    companion object {
        fun parse(rawUri: String): PgConnectionParams {
            val trimmed = rawUri.trim()
            require(trimmed.startsWith("postgres://", ignoreCase = true) || trimmed.startsWith("postgresql://", ignoreCase = true)) {
                "Connection string must start with postgresql:// or postgres://"
            }
            val uri = try {
                URI(trimmed)
            } catch (_: Exception) {
                throw IllegalArgumentException("Invalid PostgreSQL URI format")
            }
            val host = uri.host?.takeIf { it.isNotBlank() }
                ?: throw IllegalArgumentException("Missing database host in connection string")
            val port = if (uri.port > 0) uri.port else 5432
            val database = uri.rawPath?.trimStart('/')?.let { decode(it) }?.takeIf { it.isNotBlank() }
                ?: throw IllegalArgumentException("Missing database name in connection string")
            val userInfo = uri.rawUserInfo ?: throw IllegalArgumentException("Missing username/password in connection string")
            val colon = userInfo.indexOf(':')
            val username = decode(if (colon >= 0) userInfo.substring(0, colon) else userInfo)
            val password = decode(if (colon >= 0) userInfo.substring(colon + 1) else "").toCharArray()
            val queryParams = HashMap<String, String>()
            uri.rawQuery?.split('&')?.forEach { pair ->
                val eq = pair.indexOf('=')
                if (eq > 0) {
                    queryParams[decode(pair.substring(0, eq)).lowercase()] = decode(pair.substring(eq + 1))
                }
            }
            val sslMode = queryParams["sslmode"]?.lowercase() ?: "require"
            val options = queryParams["options"]
            val schemaOverride = queryParams["schema"]?.takeIf { it.isNotBlank() }
            return PgConnectionParams(
                host = host,
                port = port,
                database = database,
                username = username,
                password = password,
                sslMode = sslMode,
                schemaOverride = schemaOverride,
                options = options,
            )
        }

        private fun decode(s: String): String = URLDecoder.decode(s, StandardCharsets.UTF_8.name())
    }
}

class PostgresDirectImporter(
    private val driver: SQLiteDriver,
    private val sealer: SecretSealer,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private val supportedTables = listOf(
        "users", "bots", "channels", "files", "file_parts",
        "file_bookmarks", "file_view_states", "file_shares",
    )

    suspend fun importFromConnectionString(
        rawConnectionUri: String,
        stagingDbFile: File,
        targetDbFile: File,
        backupDir: File,
        tempDumpFile: File,
        selectedUserId: Long? = null,
        promoteOnPass: Boolean = true,
        onProgress: (String) -> Unit = {},
    ): ImportReport = withContext(Dispatchers.IO) {
        val params = PgConnectionParams.parse(rawConnectionUri)
        try {
            onProgress("Connecting to ${params.host}:${params.port} (${if (params.sslMode == "disable") "TCP" else "TLS"})…")
            tempDumpFile.parentFile?.mkdirs()
            PgWireSession.open(params).use { pg ->
                pg.simpleQuery("BEGIN TRANSACTION READ ONLY")
                val schema = params.schemaOverride ?: detectSchema(pg)
                onProgress("Inspecting schema '$schema'…")
                val existingTables = queryExistingTables(pg, schema)
                val targetTables = supportedTables.filter { it in existingTables }
                require(targetTables.isNotEmpty()) {
                    "No teldrive tables found in schema '$schema'"
                }
                BufferedOutputStream(FileOutputStream(tempDumpFile), 64 * 1024).use { out ->
                    for (table in targetTables) {
                        val cols = queryColumns(pg, schema, table)
                        if (cols.isEmpty()) continue
                        onProgress("Streaming $schema.$table…")
                        val colList = cols.joinToString(", ") { quoteIdent(it) }
                        val header = "COPY ${quoteIdent(schema)}.${quoteIdent(table)} ($colList) FROM stdin;\n"
                        out.write(header.toByteArray(StandardCharsets.UTF_8))
                        val copySql = "COPY ${quoteIdent(schema)}.${quoteIdent(table)} ($colList) TO STDOUT"
                        var lastByte: Int = '\n'.code
                        var newlineRows = 0L
                        pg.copyToStdoutBytes(copySql) { chunk ->
                            if (chunk.isNotEmpty()) {
                                out.write(chunk)
                                lastByte = chunk.last().toInt() and 0xFF
                                for (b in chunk) {
                                    if (b == '\n'.code.toByte()) newlineRows++
                                }
                            }
                        }
                        if (lastByte != '\n'.code) {
                            out.write('\n'.code)
                            newlineRows++
                        }
                        out.write("\\.\n\n".toByteArray(StandardCharsets.UTF_8))
                        onProgress("Streamed $newlineRows row(s) from $table")
                    }
                    out.flush()
                }
                pg.simpleQuery("COMMIT")
            }
            onProgress("Reconciling imported rows in staging SQLite…")
            TeldriveImporter(driver, sealer, clockMs).importPlainDump(
                sourceFile = tempDumpFile,
                stagingDbFile = stagingDbFile,
                targetDbFile = targetDbFile,
                backupDir = backupDir,
                selectedUserId = selectedUserId,
                promoteOnPass = promoteOnPass,
            )
        } catch (t: Throwable) {
            val raw = t.message?.takeIf { it.isNotBlank() } ?: t::class.simpleName.orEmpty()
            val safeMsg = Redactor.redact("${t::class.simpleName}: $raw")
            throw IllegalStateException(safeMsg)
        } finally {
            params.clearPassword()
            runCatching { if (tempDumpFile.exists()) tempDumpFile.delete() }
        }
    }

    private fun detectSchema(pg: PgWireSession): String {
        val rows = pg.simpleQueryRows(
            "SELECT table_schema FROM information_schema.tables " +
                "WHERE table_name IN ('files', 'file_parts') " +
                "ORDER BY CASE WHEN table_schema = 'teldrive' THEN 0 WHEN table_schema = 'public' THEN 1 ELSE 2 END LIMIT 1",
        )
        return rows.firstOrNull()?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "public"
    }

    private fun queryExistingTables(pg: PgWireSession, schema: String): Set<String> {
        val safeSchema = schema.replace("'", "''")
        val rows = pg.simpleQueryRows(
            "SELECT table_name FROM information_schema.tables WHERE table_schema = '$safeSchema' AND table_type = 'BASE TABLE'",
        )
        return rows.mapNotNull { it.firstOrNull() }.toSet()
    }

    private fun queryColumns(pg: PgWireSession, schema: String, table: String): List<String> {
        val safeSchema = schema.replace("'", "''")
        val safeTable = table.replace("'", "''")
        val rows = pg.simpleQueryRows(
            "SELECT column_name FROM information_schema.columns " +
                "WHERE table_schema = '$safeSchema' AND table_name = '$safeTable' " +
                "ORDER BY ordinal_position",
        )
        return rows.mapNotNull { it.firstOrNull() }
    }

    private fun quoteIdent(ident: String): String = "\"${ident.replace("\"", "\"\"")}\""
}

internal class PgWireSession private constructor(
    private val socket: Socket,
    private val input: DataInputStream,
    private val output: DataOutputStream,
) : AutoCloseable {

    fun simpleQuery(sql: String) {
        simpleQueryRows(sql)
    }

    fun simpleQueryRows(sql: String): List<List<String?>> {
        sendQuery(sql)
        val rows = ArrayList<List<String?>>()
        var errorMsg: String? = null
        while (true) {
            val type = input.readByte().toInt().toChar()
            val len = input.readInt()
            val body = readExact(len - 4)
            when (type) {
                'D' -> rows.add(parseDataRow(body))
                'E' -> errorMsg = parseErrorMessage(body)
                'Z' -> break
                else -> Unit
            }
        }
        if (errorMsg != null) throw IllegalStateException(errorMsg)
        return rows
    }

    fun copyToStdoutBytes(copySql: String, onChunk: (ByteArray) -> Unit): Long {
        sendQuery(copySql)
        var count = 0L
        var errorMsg: String? = null
        while (true) {
            val type = input.readByte().toInt().toChar()
            val len = input.readInt()
            val body = readExact(len - 4)
            when (type) {
                'd' -> {
                    onChunk(body)
                    count++
                }
                'E' -> errorMsg = parseErrorMessage(body)
                'Z' -> break
                else -> Unit
            }
        }
        if (errorMsg != null) throw IllegalStateException(errorMsg)
        return count
    }

    private fun sendQuery(sql: String) {
        val bytes = sql.toByteArray(StandardCharsets.UTF_8)
        output.writeByte('Q'.code)
        output.writeInt(4 + bytes.size + 1)
        output.write(bytes)
        output.writeByte(0)
        output.flush()
    }

    private fun readExact(length: Int): ByteArray {
        require(length in 0..MAX_FRAME_BYTES) { "PostgreSQL frame size out of bounds: $length" }
        val buf = ByteArray(length)
        input.readFully(buf)
        return buf
    }

    override fun close() {
        runCatching {
            output.writeByte('X'.code)
            output.writeInt(4)
            output.flush()
        }
        runCatching { socket.close() }
    }

    companion object {
        private const val PROTOCOL_VERSION_3_0 = 196608
        private const val SSL_REQUEST_CODE = 80877103
        private const val MAX_FRAME_BYTES = 64 * 1024 * 1024

        fun open(params: PgConnectionParams): PgWireSession {
            val rawSocket = Socket()
            rawSocket.soTimeout = 60_000
            rawSocket.connect(InetSocketAddress(params.host, params.port), 15_000)

            val activeSocket: Socket = if (params.sslMode == "disable") {
                rawSocket
            } else {
                val out = DataOutputStream(rawSocket.getOutputStream())
                out.writeInt(8)
                out.writeInt(SSL_REQUEST_CODE)
                out.flush()
                val resp = rawSocket.getInputStream().read()
                if (resp != 'S'.code) {
                    rawSocket.close()
                    throw IllegalStateException("PostgreSQL server refused TLS upgrade (sslmode=${params.sslMode})")
                }
                val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
                val ssl = factory.createSocket(rawSocket, params.host, params.port, true) as SSLSocket
                val sslParams: SSLParameters = ssl.sslParameters
                if (!params.host.matches(Regex("""^\d+\.\d+\.\d+\.\d+$"""))) {
                    sslParams.serverNames = listOf(SNIHostName(params.host))
                }
                if (params.sslMode != "no-verify") {
                    sslParams.endpointIdentificationAlgorithm = "HTTPS"
                }
                ssl.sslParameters = sslParams
                ssl.startHandshake()
                ssl
            }

            val din = DataInputStream(BufferedInputStream(activeSocket.getInputStream(), 64 * 1024))
            val dout = DataOutputStream(BufferedOutputStream(activeSocket.getOutputStream(), 16 * 1024))
            val session = PgWireSession(activeSocket, din, dout)
            try {
                session.sendStartup(params)
                session.completeAuthAndReady(params)
                return session
            } catch (t: Throwable) {
                runCatching { activeSocket.close() }
                throw t
            }
        }
    }

    private fun sendStartup(params: PgConnectionParams) {
        val body = ByteArrayOutputStream()
        DataOutputStream(body).use { s ->
            s.writeInt(PROTOCOL_VERSION_3_0)
            writeCString(s, "user")
            writeCString(s, params.username)
            writeCString(s, "database")
            writeCString(s, params.database)
            writeCString(s, "client_encoding")
            writeCString(s, "UTF8")
            writeCString(s, "application_name")
            writeCString(s, "vaultline_importer")
            val effectiveOptions = params.options?.takeIf { it.isNotBlank() }
                ?: if (params.host.contains(".neon.tech", ignoreCase = true)) {
                    val endpoint = params.host.substringBefore('.').removeSuffix("-pooler")
                    if (endpoint.isNotBlank()) "endpoint=$endpoint" else null
                } else {
                    null
                }
            if (effectiveOptions != null) {
                writeCString(s, "options")
                writeCString(s, effectiveOptions)
            }
            s.writeByte(0)
        }
        val payload = body.toByteArray()
        output.writeInt(4 + payload.size)
        output.write(payload)
        output.flush()
    }

    private fun completeAuthAndReady(params: PgConnectionParams) {
        var scramClient: ScramSha256Client? = null
        while (true) {
            val type = input.readByte().toInt().toChar()
            val len = input.readInt()
            val body = readExact(len - 4)
            when (type) {
                'R' -> {
                    val code = readIntBe(body, 0)
                    when (code) {
                        0 -> Unit // AuthenticationOk
                        3 -> sendPasswordMessage(String(params.password))
                        5 -> {
                            val salt = body.copyOfRange(4, 8)
                            sendPasswordMessage(md5Password(params.username, params.password, salt))
                        }
                        10 -> { // AuthenticationSASL
                            val client = ScramSha256Client(params.password)
                            scramClient = client
                            val first = client.clientFirstMessage().toByteArray(StandardCharsets.UTF_8)
                            val mech = "SCRAM-SHA-256".toByteArray(StandardCharsets.UTF_8)
                            output.writeByte('p'.code)
                            output.writeInt(4 + mech.size + 1 + 4 + first.size)
                            output.write(mech)
                            output.writeByte(0)
                            output.writeInt(first.size)
                            output.write(first)
                            output.flush()
                        }
                        11 -> { // AuthenticationSASLContinue
                            val serverFirst = String(body, 4, body.size - 4, StandardCharsets.UTF_8)
                            val client = scramClient ?: throw IllegalStateException("Unexpected SASLContinue")
                            val finalMsg = client.processServerFirst(serverFirst).toByteArray(StandardCharsets.UTF_8)
                            output.writeByte('p'.code)
                            output.writeInt(4 + finalMsg.size)
                            output.write(finalMsg)
                            output.flush()
                        }
                        12 -> { // AuthenticationSASLFinal
                            val serverFinal = String(body, 4, body.size - 4, StandardCharsets.UTF_8)
                            scramClient?.verifyServerFinal(serverFinal)
                        }
                        else -> throw IllegalStateException("Unsupported PostgreSQL authentication code: $code")
                    }
                }
                'E' -> throw IllegalStateException(parseErrorMessage(body))
                'Z' -> return
                else -> Unit
            }
        }
    }

    private fun sendPasswordMessage(pw: String) {
        val bytes = pw.toByteArray(StandardCharsets.UTF_8)
        output.writeByte('p'.code)
        output.writeInt(4 + bytes.size + 1)
        output.write(bytes)
        output.writeByte(0)
        output.flush()
    }

    private fun writeCString(out: DataOutputStream, text: String) {
        out.write(text.toByteArray(StandardCharsets.UTF_8))
        out.writeByte(0)
    }

    private fun readIntBe(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 24) or
            ((buf[offset + 1].toInt() and 0xFF) shl 16) or
            ((buf[offset + 2].toInt() and 0xFF) shl 8) or
            (buf[offset + 3].toInt() and 0xFF)

    private fun parseDataRow(buf: ByteArray): List<String?> {
        val count = ((buf[0].toInt() and 0xFF) shl 8) or (buf[1].toInt() and 0xFF)
        var pos = 2
        val out = ArrayList<String?>(count)
        repeat(count) {
            val colLen = readIntBe(buf, pos)
            pos += 4
            if (colLen < 0) {
                out.add(null)
            } else {
                out.add(String(buf, pos, colLen, StandardCharsets.UTF_8))
                pos += colLen
            }
        }
        return out
    }

    private fun parseErrorMessage(buf: ByteArray): String {
        var pos = 0
        var message: String? = null
        var detail: String? = null
        while (pos < buf.size && buf[pos].toInt() != 0) {
            val field = buf[pos++].toInt().toChar()
            val end = buf.indexOfFrom(0, pos)
            val text = String(buf, pos, end - pos, StandardCharsets.UTF_8)
            pos = end + 1
            if (field == 'M') message = text
            if (field == 'D') detail = text
        }
        return listOfNotNull(message, detail).joinToString(" — ").ifBlank { "PostgreSQL server error" }
    }

    private fun ByteArray.indexOfFrom(target: Byte, start: Int): Int {
        for (i in start until size) if (this[i] == target) return i
        return size
    }

    private fun md5Password(user: String, password: CharArray, salt: ByteArray): String {
        val inner = md5Hex(String(password).toByteArray(StandardCharsets.UTF_8) + user.toByteArray(StandardCharsets.UTF_8))
        val outer = md5Hex(inner.toByteArray(StandardCharsets.UTF_8) + salt)
        return "md5$outer"
    }

    private fun md5Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("MD5").digest(bytes).joinToString("") { "%02x".format(it) }
}

internal class ScramSha256Client(private val password: CharArray) {
    private val clientNonce: String
    private lateinit var clientFirstBare: String
    private lateinit var serverSignature: ByteArray

    init {
        val raw = ByteArray(18)
        SecureRandom().nextBytes(raw)
        clientNonce = Base64.getEncoder().encodeToString(raw)
    }

    fun clientFirstMessage(): String {
        clientFirstBare = "n=,r=$clientNonce"
        return "n,,$clientFirstBare"
    }

    fun processServerFirst(serverFirst: String): String {
        val attrs = serverFirst.split(',').associate {
            val eq = it.indexOf('=')
            it.substring(0, eq) to it.substring(eq + 1)
        }
        val combinedNonce = attrs["r"] ?: throw IllegalStateException("SCRAM missing nonce")
        require(combinedNonce.startsWith(clientNonce)) { "SCRAM server nonce mismatch" }
        val salt = Base64.getDecoder().decode(attrs["s"] ?: throw IllegalStateException("SCRAM missing salt"))
        val iterations = attrs["i"]?.toIntOrNull()?.takeIf { it >= 4096 }
            ?: throw IllegalStateException("SCRAM invalid iteration count")

        val saltedPassword = pbkdf2HmacSha256(password, salt, iterations)
        val clientKey = hmacSha256(saltedPassword, "Client Key".toByteArray(StandardCharsets.UTF_8))
        val storedKey = sha256(clientKey)
        val clientFinalWithoutProof = "c=biws,r=$combinedNonce"
        val authMessage = "$clientFirstBare,$serverFirst,$clientFinalWithoutProof".toByteArray(StandardCharsets.UTF_8)
        val clientSignature = hmacSha256(storedKey, authMessage)
        val clientProof = ByteArray(clientKey.size) { i -> (clientKey[i].toInt() xor clientSignature[i].toInt()).toByte() }
        val serverKey = hmacSha256(saltedPassword, "Server Key".toByteArray(StandardCharsets.UTF_8))
        serverSignature = hmacSha256(serverKey, authMessage)
        saltedPassword.fill(0)
        clientKey.fill(0)
        serverKey.fill(0)
        return "$clientFinalWithoutProof,p=${Base64.getEncoder().encodeToString(clientProof)}"
    }

    fun verifyServerFinal(serverFinal: String) {
        if (serverFinal.startsWith("e=")) {
            throw IllegalStateException("SCRAM authentication rejected: ${serverFinal.removePrefix("e=")}")
        }
        val expected = "v=${Base64.getEncoder().encodeToString(serverSignature)}"
        require(MessageDigest.isEqual(expected.toByteArray(StandardCharsets.UTF_8), serverFinal.toByteArray(StandardCharsets.UTF_8))) {
            "SCRAM server signature mismatch"
        }
    }

    private fun pbkdf2HmacSha256(pw: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pw, salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    private fun sha256(data: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(data)
}
