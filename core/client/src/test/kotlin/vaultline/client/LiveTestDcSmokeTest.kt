/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * SPDX-License-Identifier: Apache-2.0
 */
package vaultline.client

/**
 * Smoke test non-akun opt-in ke Telegram Test DC2 (149.154.167.40:443) buat bukti interop wire:
 * bikin auth_key 2048-bit lalu panggil help.getConfig tanpa login, tanpa data user, dan tanpa nge-log secret.
 * Aktif cuma kalau -Dvaultline.liveTestDcProbe=true biar unit test offline tetep deterministik.
 */

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import vaultline.mtproto.AuthKeyRecord
import vaultline.mtproto.Input
import vaultline.mtproto.MtprotoSession
import vaultline.mtproto.ObfuscatedTransport
import vaultline.mtproto.OfficialTelegramKeys
import vaultline.mtproto.OutgoingRequest
import vaultline.mtproto.Output
import vaultline.mtproto.TransportFrame
import vaultline.tl.ApiFunctions
import vaultline.tl.InitConnection
import vaultline.tl.InvokeWithLayer
import vaultline.tl.TL_LAYER
import vaultline.tl.TgDcConfig
import vaultline.tl.TlWriter
import java.net.Socket

class LiveTestDcSmokeTest {

    @Test
    fun `non-account handshake and help getConfig against Telegram Test DC2`() {
        assumeTrue(
            "Skipped unless -Dvaultline.liveTestDcProbe=true",
            System.getProperty("vaultline.liveTestDcProbe") == "true",
        )
        val endpoint = BuiltInDcs.test.first { it.id == 2 }
        val protocolDcId = endpoint.id + 10_000
        val transport = ObfuscatedTransport(dcId = protocolDcId, paddedIntermediate = false)
        val session = MtprotoSession(dcId = protocolDcId, rsaKeys = OfficialTelegramKeys.testKeys)

        SocketConnector.openConnected(endpoint.host, endpoint.port, proxy = null, connectTimeoutMs = 10_000).use { sock ->
            sock.soTimeout = 15_000
            val out = sock.getOutputStream()
            val inp = sock.getInputStream()
            out.write(transport.createInitHeader())
            out.flush()

            var authCreated: AuthKeyRecord? = null
            var config: TgDcConfig? = null
            var fatal: String? = null
            val initReqId = 1L

            fun flushOutputs(outputs: List<Output>) {
                for (o in outputs) {
                    when (o) {
                        is Output.Write -> {
                            out.write(transport.encodeFrame(o.data))
                            out.flush()
                        }
                        is Output.AuthKeyCreated -> {
                            authCreated = o.record
                            // Send InvokeWithLayer(InitConnection(help.getConfig)) using Telegram public test api_id=17349
                            val wrapped = InvokeWithLayer(
                                layer = TL_LAYER,
                                query = InitConnection(
                                    apiId = 17349,
                                    deviceModel = "VaultlineProbe",
                                    systemVersion = "JVM",
                                    appVersion = "1.0.0",
                                    systemLangCode = "en",
                                    langPack = "",
                                    langCode = "en",
                                    query = ApiFunctions.helpGetConfig(),
                                ),
                            )
                            val payload = TlWriter(256).apply { wrapped.serialize(this) }.toByteArray()
                            flushOutputs(session.handle(Input.Send(OutgoingRequest(initReqId, payload, contentRelated = true))))
                        }
                        is Output.Response -> {
                            if (o.requestId == initReqId) {
                                config = TgDcConfig.decode(o.body)
                            }
                        }
                        is Output.RpcFailure -> fatal = "RPC ${o.code}: ${o.message}"
                        is Output.Fatal -> fatal = "${o.error.code}: ${o.error.detail}"
                        else -> Unit
                    }
                }
            }

            flushOutputs(session.startHandshake())
            val buf = ByteArray(16 * 1024)
            val deadline = System.currentTimeMillis() + 20_000L
            while (config == null && fatal == null && System.currentTimeMillis() < deadline) {
                val n = inp.read(buf)
                if (n < 0) break
                val frames = transport.feed(buf.copyOf(n))
                for (frame in frames) {
                    when (frame) {
                        is TransportFrame.Payload -> flushOutputs(session.handle(Input.Bytes(frame.bytes)))
                        is TransportFrame.TransportError -> fatal = "Transport error ${frame.code}"
                    }
                }
            }
            assertTrue("Test DC2 handshake/config failed: $fatal", fatal == null)
            val created = requireNotNull(authCreated) { "Expected auth_key creation on Test DC2" }
            val cfg = requireNotNull(config) { "Timed out waiting for Test DC2 help.getConfig" }
            assertEquals(true, cfg.testMode)
            assertEquals(2, cfg.thisDc)
            assertTrue("Expected dcOptions from Test DC2", cfg.dcOptions.isNotEmpty())
            println(
                "TEST_DC2_LIVE_OK: authKeyLen=${created.authKey.size} " +
                    "authKeyIdLen=${created.authKeyId.size} " +
                    "testMode=${cfg.testMode} thisDc=${cfg.thisDc} " +
                    "dcOptions=${cfg.dcOptions.size} layer=$TL_LAYER",
            )
        }
    }
}
