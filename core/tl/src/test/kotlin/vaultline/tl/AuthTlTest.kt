/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.tl
import org.junit.Assert.assertThrows

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthTlTest {

    private fun userBytes(flags: Int): ByteArray {
        val w = TlWriter(128)
        w.writeInt(TL_USER)
        w.writeInt(flags)
        w.writeInt(0) // flags2
        w.writeLong(555L)
        if ((flags and 1) != 0) w.writeLong(111L) // access_hash
        if ((flags and (1 shl 1)) != 0) w.writeString("John")
        if ((flags and (1 shl 2)) != 0) w.writeString("Doe")
        if ((flags and (1 shl 3)) != 0) w.writeString("jdoe")
        if ((flags and (1 shl 4)) != 0) w.writeString("+6281234567")
        return w.toByteArray()
    }

    private fun authorizationBytes(flags: Int, otherwiseReloginDays: Int? = null, tmpSessions: Int? = null): ByteArray {
        val w = TlWriter(256)
        w.writeInt(TL_AUTH_AUTHORIZATION)
        w.writeInt(flags)
        if ((flags and (1 shl 1)) != 0) w.writeInt(otherwiseReloginDays ?: 0)
        if ((flags and 1) != 0) w.writeInt(tmpSessions ?: 0)
        if ((flags and (1 shl 2)) != 0) w.writeBytes(byteArrayOf(7, 7, 7))
        w.writeRaw(userBytes((1 shl 0) or (1 shl 1) or (1 shl 2) or (1 shl 3) or (1 shl 4) or (1 shl 28)))
        return w.toByteArray()
    }

    @Test
    fun userDecodeFullAndEmpty() {
        val full = TgUserInfo.decode(TlReader(userBytes(1 or (1 shl 1) or (1 shl 2) or (1 shl 3) or (1 shl 4) or (1 shl 28))))
        assertEquals(555L, full.id)
        assertEquals(111L, full.accessHash)
        assertEquals("John", full.firstName)
        assertEquals("Doe", full.lastName)
        assertEquals("jdoe", full.username)
        assertEquals("+6281234567", full.phone)
        assertTrue(full.isPremium)
        assertEquals("John Doe", full.displayName)

        val ew = TlWriter(16); ew.writeInt(TL_USER_EMPTY); ew.writeLong(42L)
        val empty = TgUserInfo.decode(TlReader(ew.toByteArray()))
        assertEquals(42L, empty.id)
        assertNull(empty.username)
    }

    @Test
    fun authorizationFieldOrderWithBothOptionalInts() {
        // Urutan wire skema: otherwise_relogin_days (bit1) SEBELUM tmp_sessions (bit0).
        val result = AuthAuthorizationResult.decode(authorizationBytes(flags = 0b111, otherwiseReloginDays = 30, tmpSessions = 5))
        assertTrue(result is AuthAuthorizationResult.Authorized)
        result as AuthAuthorizationResult.Authorized
        assertTrue(result.setupPasswordRequired)
        assertEquals(5, result.tmpSessions)
        assertEquals(555L, result.user.id)
        assertEquals("jdoe", result.user.username)

        val onlySetup = AuthAuthorizationResult.decode(authorizationBytes(flags = 0b010, otherwiseReloginDays = 14))
        assertTrue(onlySetup is AuthAuthorizationResult.Authorized)
        assertNull((onlySetup as AuthAuthorizationResult.Authorized).tmpSessions)
    }

    @Test
    fun accountPasswordModPowAndUnknownAlgo() {
        val w = TlWriter(256)
        w.writeInt(TL_ACCOUNT_PASSWORD)
        w.writeInt((1 shl 0) or (1 shl 2) or (1 shl 3)) // has_recovery + has_password + hint
        w.writeInt(TL_PASSWORD_KDF_ALGO_MODPOW)
        w.writeBytes(byteArrayOf(1, 2, 3)) // salt1
        w.writeBytes(byteArrayOf(4, 5, 6)) // salt2
        w.writeInt(4) // g
        w.writeBytes(byteArrayOf(7, 7, 7, 7)) // p
        w.writeBytes(byteArrayOf(8, 8)) // srp_B
        w.writeLong(99L) // srp_id
        w.writeString("hint!")
        val info = AccountPasswordInfo.decode(w.toByteArray())
        assertTrue(info.hasPassword); assertTrue(info.hasRecovery)
        assertEquals(4, info.currentAlgo?.g)
        assertTrue(info.srpB!!.contentEquals(byteArrayOf(8, 8)))
        assertEquals(99L, info.srpId)
        assertEquals("hint!", info.hint)

        val w2 = TlWriter(128)
        w2.writeInt(TL_ACCOUNT_PASSWORD)
        w2.writeInt(1 shl 2)
        w2.writeInt(TL_PASSWORD_KDF_ALGO_UNKNOWN)
        w2.writeBytes(byteArrayOf(1))
        w2.writeLong(7L)
        val info2 = AccountPasswordInfo.decode(w2.toByteArray())
        assertNull(info2.currentAlgo)
        assertEquals(7L, info2.srpId)
        assertNull(info2.hint)
    }

    @Test
    fun sentCodeEmailTypeAndSmsType() {
        val w = TlWriter(256)
        w.writeInt(TL_AUTH_SENT_CODE)
        w.writeInt(0)
        w.writeInt(TL_AUTH_SENT_CODE_TYPE_EMAIL_CODE)
        w.writeInt((1 shl 3) or (1 shl 4))
        w.writeString("a***@mail.com")
        w.writeInt(6)
        w.writeInt(7200) // reset_available_period
        w.writeInt(1700000000) // reset_pending_date
        w.writeString("hash123")
        val decoded = AuthSentCodeResult.decode(w.toByteArray())
        assertTrue(decoded is AuthSentCodeResult.Sent)
        decoded as AuthSentCodeResult.Sent
        assertEquals("EMAIL", decoded.typeName)
        assertEquals(6, decoded.codeLength)
        assertEquals("a***@mail.com", decoded.emailPattern)
        assertEquals("hash123", decoded.phoneCodeHash)

        val ws = TlWriter(128)
        ws.writeInt(TL_AUTH_SENT_CODE); ws.writeInt(0)
        ws.writeInt(TL_AUTH_SENT_CODE_TYPE_SMS); ws.writeInt(5)
        ws.writeString("h2")
        val sms = AuthSentCodeResult.decode(ws.toByteArray()) as AuthSentCodeResult.Sent
        assertEquals("SMS", sms.typeName); assertEquals(5, sms.codeLength)
    }

    @Test
    fun sentCodeSuccessWrapsAuthorization() {
        val w = TlWriter(256)
        w.writeInt(TL_AUTH_SENT_CODE_SUCCESS)
        w.writeRaw(authorizationBytes(flags = 0))
        val decoded = AuthSentCodeResult.decode(w.toByteArray())
        assertTrue(decoded is AuthSentCodeResult.Success)
    }

    @Test
    fun loginTokenVariants() {
        val wt = TlWriter(64)
        wt.writeInt(TL_AUTH_LOGIN_TOKEN); wt.writeInt(1700000000); wt.writeBytes(byteArrayOf(1, 2, 3))
        val token = AuthLoginTokenResult.decode(wt.toByteArray()) as AuthLoginTokenResult.Token
        assertEquals(1700000000, token.expiresUnixSec)
        assertEquals(3, token.token.size)

        val wm = TlWriter(64)
        wm.writeInt(TL_AUTH_LOGIN_TOKEN_MIGRATE_TO); wm.writeInt(4); wm.writeBytes(byteArrayOf(9))
        val migrate = AuthLoginTokenResult.decode(wm.toByteArray()) as AuthLoginTokenResult.MigrateTo
        assertEquals(4, migrate.dcId)
    }

    @Test
    fun updateInspectorDetectsLoginTokenShapes() {
        val direct = TlWriter(16); direct.writeInt(TL_UPDATE_LOGIN_TOKEN)
        assertTrue(TlUpdateInspector.containsLoginToken(direct.toByteArray()))

        val short = TlWriter(32); short.writeInt(TL_UPDATE_SHORT); short.writeInt(TL_UPDATE_LOGIN_TOKEN)
        assertTrue(TlUpdateInspector.containsLoginToken(short.toByteArray()))

        val batch = TlWriter(64)
        batch.writeInt(TL_UPDATES); batch.writeInt(TL_VECTOR); batch.writeInt(1); batch.writeInt(TL_UPDATE_LOGIN_TOKEN)
        assertTrue(TlUpdateInspector.containsLoginToken(batch.toByteArray()))

        val other = TlWriter(64)
        other.writeInt(TL_UPDATES); other.writeInt(TL_VECTOR); other.writeInt(1); other.writeInt(0x12345678)
        assertFalse(TlUpdateInspector.containsLoginToken(other.toByteArray()))

        assertFalse(TlUpdateInspector.containsLoginToken(userBytes(0)))
    }

    @Test
    fun qrUriEncodingIsUrlSafeWithoutPadding() {
        val uri = QrLoginUri.encode(byteArrayOf(0xFB.toByte(), 0xFF.toByte(), 0x01))
        assertTrue(uri.startsWith("tg://login?token="))
        val token = uri.removePrefix("tg://login?token=")
        assertFalse(token.contains("+"))
        assertFalse(token.contains("/"))
        assertFalse(token.contains("="))
    }

    @Test
    fun sentCodePhoneCodeHashDecodedStrict() {
        val ok = TlWriter(128).apply {
            writeInt(TL_AUTH_SENT_CODE); writeInt(0)
            writeInt(TL_AUTH_SENT_CODE_TYPE_SMS); writeInt(5)
            writeString("hash-123")
        }.toByteArray()
        val decoded = AuthSentCodeResult.decode(ok)
        assertTrue(decoded is AuthSentCodeResult.Sent)
        assertEquals("hash-123", (decoded as AuthSentCodeResult.Sent).phoneCodeHash)

        val bad = TlWriter(128).apply {
            writeInt(TL_AUTH_SENT_CODE); writeInt(0)
            writeInt(TL_AUTH_SENT_CODE_TYPE_SMS); writeInt(5)
            writeBytes(byteArrayOf(0xFF.toByte(), 0xFE.toByte()))
        }.toByteArray()
        assertThrows(TlException.InvalidUtf8::class.java) { AuthSentCodeResult.decode(bad) }
    }
}
