/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.tl

/**
 * Unit test buat decoder login Telegram—ngecek sentCode (app/email), loginToken QR & migrate DC, parameter SRP account.Password, deteksi updateLoginToken, dan serialisasi resendCode.
 */

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthTlTest {
    @Test
    fun `decodes auth sentCode app and sms with nextType and timeout`() {
        val rawApp = TlWriter().apply {
            writeInt(TL_AUTH_SENT_CODE)
            writeInt((1 shl 1) or (1 shl 2))
            writeInt(TL_AUTH_SENT_CODE_TYPE_APP)
            writeInt(5)
            writeString("hash_abc_123")
            writeInt(TL_AUTH_CODE_TYPE_SMS)
            writeInt(60)
        }.toByteArray()

        val decoded = AuthSentCodeResult.decode(rawApp) as AuthSentCodeResult.Sent
        assertEquals("APP", decoded.typeName)
        assertEquals(5, decoded.codeLength)
        assertEquals("hash_abc_123", decoded.phoneCodeHash)
        assertEquals("SMS", decoded.nextTypeName)
        assertEquals(60, decoded.timeoutSeconds)

        val rawEmail = TlWriter().apply {
            writeInt(TL_AUTH_SENT_CODE)
            writeInt(0)
            writeInt(TL_AUTH_SENT_CODE_TYPE_EMAIL_CODE)
            writeInt(0)
            writeString("v***@example.com")
            writeInt(6)
            writeString("email_hash_456")
        }.toByteArray()

        val decodedEmail = AuthSentCodeResult.decode(rawEmail) as AuthSentCodeResult.Sent
        assertEquals("EMAIL", decodedEmail.typeName)
        assertEquals("v***@example.com", decodedEmail.emailPattern)
        assertEquals(6, decodedEmail.codeLength)
        assertEquals("email_hash_456", decodedEmail.phoneCodeHash)
    }

    @Test
    fun `decodes auth loginToken token migrateTo and success`() {
        val tokenBytes = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        val rawToken = TlWriter().apply {
            writeInt(TL_AUTH_LOGIN_TOKEN)
            writeInt(1_760_000_000)
            writeBytes(tokenBytes)
        }.toByteArray()
        val tok = AuthLoginTokenResult.decode(rawToken) as AuthLoginTokenResult.Token
        assertEquals(1_760_000_000, tok.expiresUnixSec)
        assertArrayEquals(tokenBytes, tok.token)

        val rawMigrate = TlWriter().apply {
            writeInt(TL_AUTH_LOGIN_TOKEN_MIGRATE_TO)
            writeInt(5)
            writeBytes(tokenBytes)
        }.toByteArray()
        val mig = AuthLoginTokenResult.decode(rawMigrate) as AuthLoginTokenResult.MigrateTo
        assertEquals(5, mig.dcId)
        assertArrayEquals(tokenBytes, mig.token)

        val rawSuccess = TlWriter().apply {
            writeInt(TL_AUTH_LOGIN_TOKEN_SUCCESS)
            writeInt(TL_AUTH_AUTHORIZATION)
            writeInt(0) // flags
            writeInt(TL_USER)
            writeInt((1 shl 0) or (1 shl 1) or (1 shl 2) or (1 shl 3) or (1 shl 28))
            writeInt(0) // flags2
            writeLong(987654321L)
            writeLong(11223344L) // access_hash
            writeString("Budi")
            writeString("Santoso")
            writeString("budisantoso")
        }.toByteArray()
        val success = AuthLoginTokenResult.decode(rawSuccess) as AuthLoginTokenResult.Success
        val auth = success.authorization as AuthAuthorizationResult.Authorized
        assertEquals(987654321L, auth.user.id)
        assertEquals("Budi Santoso", auth.user.displayName)
        assertEquals("budisantoso", auth.user.username)
        assertTrue(auth.user.isPremium)
    }

    @Test
    fun `decodes account password srp parameters and hint with trailing fields`() {
        val salt1 = byteArrayOf(11, 22, 33, 44)
        val salt2 = byteArrayOf(55, 66, 77, 88)
        val prime = byteArrayOf(9, 8, 7, 6, 5, 4, 3, 2)
        val srpB = byteArrayOf(12, 13, 14, 15)
        val raw = TlWriter().apply {
            writeInt(TL_ACCOUNT_PASSWORD)
            writeInt((1 shl 0) or (1 shl 2) or (1 shl 3))
            writeInt(TL_PASSWORD_KDF_ALGO_MODPOW)
            writeBytes(salt1)
            writeBytes(salt2)
            writeInt(3)
            writeBytes(prime)
            writeBytes(srpB)
            writeLong(424242L)
            writeString("nama kucing")
            // Simulated trailing new_algo / secure_random fields
            writeInt(TL_PASSWORD_KDF_ALGO_UNKNOWN)
            writeBytes(byteArrayOf(1, 2, 3))
        }.toByteArray()

        val info = AccountPasswordInfo.decode(raw)
        assertTrue(info.hasPassword)
        assertTrue(info.hasRecovery)
        assertEquals(424242L, info.srpId)
        assertEquals("nama kucing", info.hint)
        assertEquals(3, info.currentAlgo?.g)
        assertArrayEquals(salt1, info.currentAlgo?.salt1)
        assertArrayEquals(salt2, info.currentAlgo?.salt2)
        assertArrayEquals(prime, info.currentAlgo?.p)
        assertArrayEquals(srpB, info.srpB)
    }

    @Test
    fun `detects updateLoginToken standalone short and combined`() {
        val standalone = TlWriter().apply { writeInt(TL_UPDATE_LOGIN_TOKEN) }.toByteArray()
        assertTrue(TlUpdateInspector.containsLoginToken(standalone))

        val shortUpdate = TlWriter().apply {
            writeInt(TL_UPDATE_SHORT)
            writeInt(TL_UPDATE_LOGIN_TOKEN)
            writeInt(1_760_000_000)
        }.toByteArray()
        assertTrue(TlUpdateInspector.containsLoginToken(shortUpdate))

        val batch = TlWriter().apply {
            writeInt(TL_UPDATES)
            writeInt(TL_VECTOR)
            writeInt(1)
            writeInt(TL_UPDATE_LOGIN_TOKEN)
            writeInt(TL_VECTOR)
            writeInt(0)
            writeInt(TL_VECTOR)
            writeInt(0)
            writeInt(1_760_000_000)
            writeInt(1)
        }.toByteArray()
        assertTrue(TlUpdateInspector.containsLoginToken(batch))

        val unrelated = TlWriter().apply {
            writeInt(TL_UPDATE_SHORT)
            writeInt(TL_UPDATE_MESSAGE_ID)
            writeInt(123)
        }.toByteArray()
        assertFalse(TlUpdateInspector.containsLoginToken(unrelated))
    }

    @Test
    fun `serializes resendCode and importLoginToken correctly`() {
        val resendBuf = TlWriter().apply {
            ApiFunctions.authResendCode("+628123456789", "hash_xyz").serialize(this)
        }.toByteArray()
        val r1 = TlReader(resendBuf)
        assertEquals(TL_AUTH_RESEND_CODE, r1.readInt())
        assertEquals(0, r1.readInt())
        assertEquals("+628123456789", r1.readString())
        assertEquals("hash_xyz", r1.readString())
        assertEquals(0, r1.remaining)

        val token = byteArrayOf(0x0a, 0x0b, 0x0c, 0x0d)
        val importBuf = TlWriter().apply {
            ApiFunctions.authImportLoginToken(token).serialize(this)
        }.toByteArray()
        val r2 = TlReader(importBuf)
        assertEquals(TL_AUTH_IMPORT_LOGIN_TOKEN, r2.readInt())
        assertArrayEquals(token, r2.readBytes())
        assertEquals(0, r2.remaining)
    }

    @Test
    fun `qr login uri uses url safe base64 without padding or whitespace`() {
        val sample = byteArrayOf(
            0xfb.toByte(), 0xff.toByte(), 0xfe.toByte(),
            0x3e.toByte(), 0x3f.toByte(), 0xfc.toByte(),
            0x01, 0x02, 0x03, 0x04,
        )
        for (len in 1..sample.size) {
            val token = sample.copyOf(len)
            val uri = QrLoginUri.encode(token)
            assertTrue(uri.startsWith("tg://login?token="))
            val encoded = uri.removePrefix("tg://login?token=")
            assertFalse("Must not contain '+' in $encoded", encoded.contains('+'))
            assertFalse("Must not contain '/' in $encoded", encoded.contains('/'))
            assertFalse("Must not contain '=' padding in $encoded", encoded.contains('='))
            assertFalse("Must not contain whitespace in $encoded", encoded.any { it.isWhitespace() })
            val roundTrip = java.util.Base64.getUrlDecoder().decode(encoded)
            assertArrayEquals(token, roundTrip)
        }
    }

    @Test
    fun `auth sendCode writes clean CodeSettings flags zero`() {
        val raw = TlWriter().apply {
            ApiFunctions.authSendCode("+628123456789", 12345, "0123456789abcdef0123456789abcdef").serialize(this)
        }.toByteArray()
        val r = TlReader(raw)
        assertEquals(TL_AUTH_SEND_CODE, r.readInt())
        assertEquals("+628123456789", r.readString())
        assertEquals(12345, r.readInt())
        assertEquals("0123456789abcdef0123456789abcdef", r.readString())
        assertEquals(TL_CODE_SETTINGS, r.readInt())
        assertEquals(0, r.readInt())
        assertEquals(0, r.remaining)
    }

    @Test
    fun `decodes all auth sentCodeType codeType and authorization variants`() {
        val cases = listOf<Pair<String, TlWriter.() -> Unit>>(
            "APP" to {
                writeInt(TL_AUTH_SENT_CODE_TYPE_APP)
                writeInt(5)
            },
            "SMS" to {
                writeInt(TL_AUTH_SENT_CODE_TYPE_SMS)
                writeInt(5)
            },
            "CALL" to {
                writeInt(TL_AUTH_SENT_CODE_TYPE_CALL)
                writeInt(5)
            },
            "FLASH_CALL" to {
                writeInt(TL_AUTH_SENT_CODE_TYPE_FLASH_CALL)
                writeString("+1555*")
            },
            "MISSED_CALL" to {
                writeInt(TL_AUTH_SENT_CODE_TYPE_MISSED_CALL)
                writeString("+6281")
                writeInt(4)
            },
            "EMAIL" to {
                writeInt(TL_AUTH_SENT_CODE_TYPE_EMAIL_CODE)
                writeInt(0)
                writeString("a***@b.com")
                writeInt(6)
            },
            "SETUP_EMAIL_REQUIRED" to {
                writeInt(TL_AUTH_SENT_CODE_TYPE_SETUP_EMAIL)
                writeInt(0)
            },
            "FRAGMENT_SMS" to {
                writeInt(TL_AUTH_SENT_CODE_TYPE_FRAGMENT_SMS)
                writeString("https://fragment.com/code")
                writeInt(5)
            },
            "FIREBASE_SMS" to {
                writeInt(TL_AUTH_SENT_CODE_TYPE_FIREBASE_SMS)
                writeInt(0)
                writeInt(5)
            },
            "SMS_WORD" to {
                writeInt(TL_AUTH_SENT_CODE_TYPE_SMS_WORD)
                writeInt(1)
                writeString("K")
            },
            "SMS_PHRASE" to {
                writeInt(TL_AUTH_SENT_CODE_TYPE_SMS_PHRASE)
                writeInt(1)
                writeString("vault")
            },
        )
        val nextTypes = listOf(
            TL_AUTH_CODE_TYPE_SMS to "SMS",
            TL_AUTH_CODE_TYPE_CALL to "CALL",
            TL_AUTH_CODE_TYPE_FLASH_CALL to "FLASH_CALL",
            TL_AUTH_CODE_TYPE_MISSED_CALL to "MISSED_CALL",
            TL_AUTH_CODE_TYPE_FRAGMENT_SMS to "FRAGMENT_SMS",
        )
        for ((index, case) in cases.withIndex()) {
            val (expectedName, writeType) = case
            val (nextCtor, expectedNext) = nextTypes[index % nextTypes.size]
            val raw = TlWriter().apply {
                writeInt(TL_AUTH_SENT_CODE)
                writeInt(1 shl 1)
                writeType()
                writeString("hash_$index")
                writeInt(nextCtor)
            }.toByteArray()
            val decoded = AuthSentCodeResult.decode(raw) as AuthSentCodeResult.Sent
            assertEquals(expectedName, decoded.typeName)
            assertEquals(expectedNext, decoded.nextTypeName)
            assertEquals("hash_$index", decoded.phoneCodeHash)
        }

        val signUpRaw = TlWriter().apply {
            writeInt(TL_AUTH_AUTHORIZATION_SIGN_UP_REQUIRED)
            writeInt(0)
        }.toByteArray()
        assertEquals(AuthAuthorizationResult.SignUpRequired, AuthAuthorizationResult.decode(signUpRaw))

        val sentSuccessRaw = TlWriter().apply {
            writeInt(TL_AUTH_SENT_CODE_SUCCESS)
            writeInt(TL_AUTH_AUTHORIZATION_SIGN_UP_REQUIRED)
            writeInt(0)
        }.toByteArray()
        val sentSuccess = AuthSentCodeResult.decode(sentSuccessRaw) as AuthSentCodeResult.Success
        assertEquals(AuthAuthorizationResult.SignUpRequired, sentSuccess.authorization)
    }
}
