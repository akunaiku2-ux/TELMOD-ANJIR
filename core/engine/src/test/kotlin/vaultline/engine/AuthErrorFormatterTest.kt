/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.engine

/**
 * Cek ulang AuthErrorFormatter biar kode error RPC, TL, timeout IO, sama bad_msg_notification selalu kelihatan apa adanya lengkap dengan tahap dan DC-nya, nggak pernah ditelan diam-diam.
 */

import org.junit.Assert.assertTrue
import org.junit.Test
import vaultline.client.MtprotoRpcException
import vaultline.tl.TlException
import java.io.IOException
import java.net.SocketTimeoutException

class AuthErrorFormatterTest {
    @Test
    fun `preserves rpc codes stage dc and hint`() {
        val cases = listOf(
            MtprotoRpcException(400, "API_ID_INVALID") to "API_ID_INVALID",
            MtprotoRpcException(400, "API_ID_PUBLISHED_FLOOD") to "API_ID_PUBLISHED_FLOOD",
            MtprotoRpcException(406, "UPDATE_APP_TO_LOGIN") to "UPDATE_APP_TO_LOGIN",
            MtprotoRpcException(400, "PHONE_NUMBER_INVALID") to "PHONE_NUMBER_INVALID",
            MtprotoRpcException(400, "PHONE_NUMBER_FLOOD") to "PHONE_NUMBER_FLOOD",
            MtprotoRpcException(400, "SMS_CODE_CREATE_FAILED") to "SMS_CODE_CREATE_FAILED",
            MtprotoRpcException(303, "PHONE_MIGRATE_5") to "PHONE_MIGRATE_5",
            MtprotoRpcException(400, "AUTH_TOKEN_INVALID") to "AUTH_TOKEN_INVALID",
            MtprotoRpcException(400, "SRP_ID_INVALID") to "SRP_ID_INVALID",
        )
        for ((err, expectedCode) in cases) {
            val formatted = AuthErrorFormatter.format(err, stage = "auth.sendCode", dcId = 5, useTestDc = false)
            assertTrue("Expected $expectedCode in: $formatted", formatted.contains(expectedCode))
            assertTrue("Expected stage in: $formatted", formatted.contains("auth.sendCode"))
            assertTrue("Expected PROD DC5 in: $formatted", formatted.contains("PROD DC5"))
            assertTrue("Expected Hint in: $formatted", formatted.contains("Hint:"))
        }
    }

    @Test
    fun `formats tl unknown constructor io timeout io error and bad msg notification transparently`() {
        val tl = AuthErrorFormatter.format(
            TlException.UnknownConstructor(0x12345678, "auth.SentCode"),
            stage = "auth.sendCode",
            dcId = 2,
            useTestDc = true,
        )
        assertTrue(tl.contains("0x12345678"))
        assertTrue(tl.contains("auth.SentCode"))
        assertTrue(tl.contains("TEST DC2"))

        val timeout = AuthErrorFormatter.format(
            SocketTimeoutException("read timed out"),
            stage = "auth.exportLoginToken",
            dcId = 2,
            useTestDc = false,
        )
        assertTrue(timeout.contains("IO_TIMEOUT"))
        assertTrue(timeout.contains("auth.exportLoginToken"))

        val io = AuthErrorFormatter.format(
            IOException("connection reset"),
            stage = "auth.importLoginToken",
            dcId = 5,
            useTestDc = false,
        )
        assertTrue(io.contains("IO_ERROR"))
        assertTrue(io.contains("PROD DC5"))

        val badMsg = AuthErrorFormatter.format(
            IllegalStateException("bad_msg_notification code=16 exceeded retries"),
            stage = "auth.sendCode",
            dcId = 2,
            useTestDc = false,
        )
        assertTrue(badMsg.contains("BAD_MSG_NOTIFICATION"))
        assertTrue(badMsg.contains("SNTP"))
    }
}
