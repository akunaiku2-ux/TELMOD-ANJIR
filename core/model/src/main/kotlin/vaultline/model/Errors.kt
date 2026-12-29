/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 * AMAN AAAA KETUAAA
 */
package vaultline.model

/**
 * Hirarki sealed class EngineError dan ErrorCategory buat ngasih kode error yang jelas (flood wait, read-only, missing part size, dll) plus auto-redact pesannya lewat toErrorInfo() sebelum nyampe layar user.
 */

import kotlinx.serialization.Serializable

@Serializable
data class ErrorInfo(
    val code: String,
    val category: ErrorCategory,
    val message: String,
    val sourceDataSafe: Boolean = true,
    val retrySafe: Boolean = false,
    val correlationId: String? = null,
    val retryAfterSeconds: Int? = null,
)

@Serializable
enum class ErrorCategory {
    AUTHENTICATION,
    AUTHORIZATION,
    NETWORK,
    TIMEOUT,
    RATE_LIMIT,
    STORAGE_CHANNEL,
    FILE_METADATA,
    TRANSFER,
    IMPORT,
    VERIFICATION,
    PERMISSION,
    LOCAL_STORAGE,
    CACHE,
    DRIVE_PROVIDER,
    EXTERNAL_PLAYER,
    DATABASE,
    INTERNAL,
    UNSUPPORTED_FORMAT,
    UNKNOWN,
}

sealed class EngineError(
    val code: String,
    val category: ErrorCategory,
    override val message: String,
    val sourceDataSafe: Boolean = true,
    val retrySafe: Boolean = false,
    val retryAfterSeconds: Int? = null,
    val correlationId: String? = null,
    cause: Throwable? = null,
) : Exception(message, cause) {
    class AuthRequired(message: String = "Authentication required") :
        EngineError("AUTH_REQUIRED", ErrorCategory.AUTHENTICATION, message)

    class ReadOnly(message: String = "Archive is in read-only safety mode") :
        EngineError("READ_ONLY", ErrorCategory.AUTHORIZATION, message)

    class FloodWait(val seconds: Int, message: String = "Rate limited for ${seconds}s") :
        EngineError(
            code = "FLOOD_WAIT",
            category = ErrorCategory.RATE_LIMIT,
            message = message,
            retrySafe = true,
            retryAfterSeconds = seconds,
        )

    class NetworkUnavailable(message: String = "Network unavailable", cause: Throwable? = null) :
        EngineError("NETWORK_UNAVAILABLE", ErrorCategory.NETWORK, message, retrySafe = true, cause = cause)

    class NotFound(message: String = "Item not found") :
        EngineError("NOT_FOUND", ErrorCategory.FILE_METADATA, message)

    class NameConflict(message: String = "An item with that name already exists") :
        EngineError("NAME_CONFLICT", ErrorCategory.FILE_METADATA, message)

    class MissingPartSize(message: String = "Part size metadata missing; run backfill first") :
        EngineError("MISSING_PART_SIZE", ErrorCategory.FILE_METADATA, message)

    class IntegrityFailed(message: String = "Integrity check failed") :
        EngineError("INTEGRITY_FAILED", ErrorCategory.VERIFICATION, message)

    class SourceChanged(message: String = "Source file changed during upload") :
        EngineError("SOURCE_CHANGED", ErrorCategory.TRANSFER, message, retrySafe = true)

    class DiskFull(message: String = "Insufficient local storage space") :
        EngineError("DISK_FULL", ErrorCategory.LOCAL_STORAGE, message)

    class PermissionDenied(message: String = "Permission denied") :
        EngineError("PERMISSION_DENIED", ErrorCategory.PERMISSION, message)

    class EncryptedUnsupported(message: String = "Encrypted files are not supported") :
        EngineError("ENCRYPTED_UNSUPPORTED", ErrorCategory.UNSUPPORTED_FORMAT, message)

    class AlreadyRunning(message: String = "Operation is already running") :
        EngineError("ALREADY_RUNNING", ErrorCategory.TRANSFER, message)

    class Internal(correlationId: String, message: String = "Internal error", cause: Throwable? = null) :
        EngineError("INTERNAL", ErrorCategory.INTERNAL, message, correlationId = correlationId, cause = cause)

    fun toErrorInfo(): ErrorInfo = ErrorInfo(
        code = code,
        category = category,
        message = Redactor.redact(message),
        sourceDataSafe = sourceDataSafe,
        retrySafe = retrySafe,
        correlationId = correlationId,
        retryAfterSeconds = retryAfterSeconds,
    )
}
