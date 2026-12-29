/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.engine

/**
 * Ngubah error RPC Telegram yang kaku (kayak PHONE_NUMBER_FLOOD, API_ID_INVALID, AUTH_TOKEN_EXPIRED, atau NetworkUnavailable)
 * jadi pesan bahasa Indonesia yang manusiawi sambil tetep nyensor detail sensitif via Redactor.
 */

import vaultline.client.MtprotoRpcException
import vaultline.client.RpcAction
import vaultline.model.EngineError
import vaultline.model.Redactor
import vaultline.tl.TlException
import java.io.IOException
import java.net.SocketTimeoutException

object AuthErrorFormatter {
    fun format(
        throwable: Throwable,
        stage: String? = null,
        dcId: Int? = null,
        useTestDc: Boolean = false,
    ): String {
        val context = buildContext(stage, dcId, useTestDc)
        val (code, detail, hint) = when (throwable) {
            is EngineError.FloodWait -> Triple(
                "FLOOD_WAIT_${throwable.seconds}",
                "Terlalu banyak percobaan",
                "Tunggu ${throwable.seconds} detik lalu coba lagi.",
            )
            is MtprotoRpcException -> formatRpc(throwable)
            is TlException.UnknownConstructor -> {
                val hex = "0x${throwable.id.toUInt().toString(16)}"
                Triple(
                    "TL_UNKNOWN_CONSTRUCTOR ($hex)",
                    "Konstruktor TL tidak dikenal untuk ${throwable.typeName}",
                    "Perbarui definisi TL pada layer aktif.",
                )
            }
            is TlException -> Triple(
                "TL_${throwable::class.simpleName?.uppercase() ?: "ERROR"}",
                Redactor.redact(throwable.message ?: "Gagal decode respons TL"),
                "Periksa kompatibilitas TL layer dan log diagnostik.",
            )
            is SocketTimeoutException -> Triple(
                "IO_TIMEOUT",
                Redactor.redact(throwable.message ?: "Koneksi ke server Telegram timeout"),
                "Periksa koneksi internet, proxy, atau firewall jaringan.",
            )
            is IOException -> Triple(
                "IO_ERROR",
                Redactor.redact(throwable.message ?: throwable::class.simpleName ?: "Gagal I/O socket"),
                "Periksa jaringan/proxy lalu coba lagi.",
            )
            is EngineError.NetworkUnavailable -> Triple(
                "NETWORK_UNAVAILABLE",
                Redactor.redact(throwable.message),
                "Pastikan internet aktif dan DC Telegram tidak terblokir.",
            )
            else -> {
                val raw = Redactor.redact(throwable.message ?: throwable::class.simpleName ?: "Login error")
                if (raw.contains("bad_msg_notification", ignoreCase = true)) {
                    Triple(
                        "BAD_MSG_NOTIFICATION",
                        raw,
                        "Periksa sinkronisasi jam otomatis perangkat (SNTP) lalu coba lagi.",
                    )
                } else {
                    Triple(
                        throwable::class.simpleName?.uppercase() ?: "AUTH_ERROR",
                        raw,
                        null,
                    )
                }
            }
        }
        return buildString {
            append('[').append(code).append("] ")
            if (context.isNotEmpty()) {
                append(context).append(" · ")
            }
            append(detail)
            if (!hint.isNullOrBlank()) {
                append(" Hint: ").append(hint)
            }
        }
    }

    private fun buildContext(stage: String?, dcId: Int?, useTestDc: Boolean): String {
        val parts = ArrayList<String>(2)
        if (!stage.isNullOrBlank()) {
            parts.add("Tahap: $stage")
        }
        if (dcId != null) {
            val env = if (useTestDc) "TEST DC$dcId" else "PROD DC$dcId"
            parts.add(env)
        } else if (useTestDc) {
            parts.add("TEST DC")
        }
        return parts.joinToString(" · ")
    }

    private fun formatRpc(ex: MtprotoRpcException): Triple<String, String, String?> {
        val msg = ex.rpcMessage.trim()
        val safeMsg = Redactor.redact(msg.ifEmpty { "RPC_${ex.code}" })
        val action = ex.action
        val label = if (msg.isNotEmpty()) "RPC ${ex.code} $safeMsg" else "RPC ${ex.code}"
        val (detail, hint) = when {
            action is RpcAction.FloodWait ->
                "Terlalu banyak percobaan." to "Tunggu ${action.seconds} detik lalu coba lagi."
            action is RpcAction.MigrateDc ->
                "Akun/nomor harus dihubungkan ke DC${action.dcId} (${action.kind}_MIGRATE_${action.dcId})." to
                    "Aplikasi akan mengalihkan koneksi otomatis; ulangi jika gagal karena jaringan."
            msg == "API_ID_INVALID" ->
                "API ID atau API Hash ditolak Telegram." to
                    "Periksa kembali pasangan API ID & API Hash di my.telegram.org (tanpa spasi)."
            msg == "API_ID_PUBLISHED_FLOOD" ->
                "API ID ini dibatasi sementara oleh Telegram." to
                    "Gunakan API ID & API Hash pribadi baru dari my.telegram.org."
            msg == "UPDATE_APP_TO_LOGIN" ->
                "Telegram menolak login karena versi klien/layer dianggap usang." to
                    "Perbarui TL layer atau gunakan login QR / periksa info aplikasi di initConnection."
            msg == "PHONE_NUMBER_INVALID" ->
                "Format nomor telepon ditolak Telegram." to
                    "Gunakan kode negara lengkap, misalnya +628123456789."
            msg == "PHONE_NUMBER_BANNED" ->
                "Nomor telepon ini diblokir oleh Telegram." to
                    "Gunakan nomor lain atau hubungi dukungan Telegram."
            msg == "PHONE_NUMBER_FLOOD" ->
                "Terlalu banyak permintaan OTP untuk nomor ini." to
                    "Tunggu beberapa saat sebelum meminta kode lagi atau coba login QR."
            msg == "PHONE_NUMBER_UNOCCUPIED" ->
                "Nomor ini belum terdaftar di Telegram." to
                    "Daftarkan akun terlebih dahulu lewat aplikasi Telegram resmi."
            msg == "PHONE_CODE_INVALID" ->
                "Kode OTP tidak cocok." to
                    "Pastikan kode terbaru dari aplikasi Telegram atau SMS dimasukkan dengan benar."
            msg == "PHONE_CODE_EXPIRED" ->
                "Kode OTP sudah kedaluwarsa." to
                    "Tekan Kirim Ulang Kode untuk meminta kode baru."
            msg == "PHONE_CODE_EMPTY" ->
                "Kode OTP kosong." to
                    "Masukkan kode OTP terlebih dahulu."
            msg == "PHONE_CODE_HASH_EMPTY" ->
                "Hash sesi OTP tidak ditemukan." to
                    "Kirim ulang kode OTP untuk memulai sesi baru."
            msg == "PASSWORD_HASH_INVALID" ->
                "Kata sandi 2FA tidak cocok." to
                    "Periksa kembali kata sandi cloud (2FA) Telegram Anda."
            msg == "SRP_PASSWORD_CHANGED" ->
                "Kata sandi 2FA baru saja berubah." to
                    "Masukkan kata sandi 2FA terbaru."
            msg == "SRP_ID_INVALID" ->
                "Sesi parameter SRP 2FA sudah kedaluwarsa." to
                    "Tekan Verifikasi 2FA sekali lagi agar parameter SRP diambil ulang."
            msg == "AUTH_TOKEN_EXPIRED" ->
                "Token QR sudah kedaluwarsa." to
                    "Tekan Muat Ulang QR untuk membuat token baru."
            msg == "AUTH_TOKEN_ALREADY_ACCEPTED" ->
                "Token QR sudah diterima oleh sesi lain." to
                    "Muat ulang QR jika login belum selesai."
            msg == "AUTH_TOKEN_INVALID" ->
                "Token QR tidak valid atau tidak cocok di DC target." to
                    "Buat kode QR baru lalu pindai ulang dari aplikasi Telegram resmi."
            msg == "AUTH_RESTART" ->
                "Sesi autentikasi dimulai ulang oleh Telegram." to
                    "Ulangi permintaan login dari awal."
            msg == "SEND_CODE_UNAVAILABLE" ->
                "Semua metode pengiriman OTP sedang tidak tersedia." to
                    "Coba login via QR dari perangkat Telegram yang sudah aktif."
            msg == "SMS_CODE_CREATE_FAILED" ->
                "Telegram gagal membuat/mengirim SMS OTP." to
                    "Cek pesan login di aplikasi Telegram aktif atau gunakan login QR."
            msg == "CONNECTION_LAYER_INVALID" ->
                "Versi TL layer tidak diterima server Telegram." to
                    "Periksa konstanta TL_LAYER pada build aplikasi."
            else ->
                "Server Telegram menolak permintaan ($safeMsg)." to
                    "Salin pesan ini dan periksa log di menu Diagnostik."
        }
        return Triple(label, detail, hint)
    }
}
