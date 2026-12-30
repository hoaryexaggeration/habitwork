package com.habitwork.app.data.backup

import com.habitwork.app.data.remote.RawApiResponse
import com.habitwork.app.data.remote.SocialApiClient
import com.habitwork.app.domain.backup.BackupDownload
import com.habitwork.app.domain.backup.BackupErrorKind
import com.habitwork.app.domain.backup.BackupException
import com.habitwork.app.domain.backup.BackupMetadata
import com.habitwork.app.domain.social.SocialApiException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

interface BackupRemoteDataSource {
    suspend fun metadata(): BackupMetadata?
    suspend fun upload(
        payload: ByteArray,
        baseRevision: Int,
        deviceLabel: String?,
        idempotencyKey: String? = null,
    ): BackupMetadata
    suspend fun download(): BackupDownload
    suspend fun delete()
}

@Serializable
private data class BackupMetadataDto(
    val exists: Boolean = false,
    val revision: Int = 0,
    val schemaVersion: Int = 0,
    val appVersion: String? = null,
    val sizeBytes: Int = 0,
    val updatedAt: String = "",
    val deviceLabel: String? = null,
)

@Serializable
private data class BackupErrorEnvelopeDto(val error: BackupErrorBodyDto)

@Serializable
private data class BackupErrorBodyDto(
    val code: String = "",
    val message: String = "",
    val payloadSha256: String? = null,
    val revision: Int? = null,
)

class BackupApi(
    private val api: SocialApiClient,
) : BackupRemoteDataSource {
    private val json = Json { ignoreUnknownKeys = true }

    private fun mapException(e: SocialApiException): BackupException = when (e.code) {
        "OFFLINE" -> BackupException(
            BackupErrorKind.OFFLINE,
            "No internet. Connect and try again.",
        )
        "SESSION_EXPIRED", "NOT_SIGNED_IN" -> BackupException(
            BackupErrorKind.SESSION_EXPIRED,
            "Your session ended. Sign in again to keep backing up.",
        )
        else -> BackupException(
            BackupErrorKind.SERVER,
            "The server had a problem. The cloud copy did not change.",
        )
    }

    private fun errorFrom(response: RawApiResponse): BackupException {
        val body = try {
            json.decodeFromString<BackupErrorEnvelopeDto>(
                response.body.toString(Charsets.UTF_8)
            ).error
        } catch (_: Throwable) {
            BackupErrorBodyDto()
        }
        val retryAfter = response.headers["retry-after"]?.toIntOrNull()
        return when {
            response.status == 401 || body.code == "SESSION_EXPIRED" -> BackupException(
                BackupErrorKind.SESSION_EXPIRED,
                "Your session ended. Sign in again to keep backing up.",
            )
            response.status == 429 || body.code == "RATE_LIMITED" -> BackupException(
                BackupErrorKind.RATE_LIMITED,
                "Too many backups. Try again in ${retryAfter ?: 60} seconds.",
                retryAfterSeconds = retryAfter,
            )
            response.status == 413 || body.code == "BACKUP_TOO_LARGE" -> BackupException(
                BackupErrorKind.TOO_LARGE,
                "Your data is larger than the 10 MB limit. The cloud copy did not change.",
            )
            response.status == 422 || body.code == "BACKUP_INVALID" -> BackupException(
                BackupErrorKind.INVALID,
                "HabitWork could not prepare this backup. The cloud copy did not change.",
            )
            response.status == 409 && body.code == "BACKUP_IDEMPOTENCY_CONFLICT" -> BackupException(
                BackupErrorKind.IDEMPOTENCY_CONFLICT,
                "This retry does not match the original upload.",
            )
            response.status == 409 || body.code == "BACKUP_CHANGED" -> BackupException(
                BackupErrorKind.CONFLICT,
                "The cloud copy is newer.",
                cloudSha256 = body.payloadSha256,
            )
            response.status == 404 || body.code == "BACKUP_NOT_FOUND" -> BackupException(
                BackupErrorKind.NOT_FOUND,
                "No cloud backup found for this account.",
            )
            else -> BackupException(
                BackupErrorKind.SERVER,
                "The server had a problem. The cloud copy did not change.",
            )
        }
    }

    private fun metadataFrom(dto: BackupMetadataDto): BackupMetadata = BackupMetadata(
        revision = dto.revision,
        schemaVersion = dto.schemaVersion,
        appVersion = dto.appVersion,
        sizeBytes = dto.sizeBytes,
        updatedAt = dto.updatedAt,
        deviceLabel = dto.deviceLabel,
    )

    override suspend fun metadata(): BackupMetadata? {
        val response = try {
            api.rawRequest("GET", "/backup")
        } catch (e: SocialApiException) {
            throw mapException(e)
        }
        if (response.status !in 200..299) throw errorFrom(response)
        val dto = try {
            json.decodeFromString<BackupMetadataDto>(response.body.toString(Charsets.UTF_8))
        } catch (_: Throwable) {
            throw BackupException(
                BackupErrorKind.SERVER,
                "The server had a problem. The cloud copy did not change.",
            )
        }
        return if (dto.exists) metadataFrom(dto) else null
    }

    override suspend fun upload(
        payload: ByteArray,
        baseRevision: Int,
        deviceLabel: String?,
        idempotencyKey: String?,
    ): BackupMetadata {
        val headers = buildMap {
            put("Content-Type", "application/json; charset=utf-8")
            put("X-Backup-Base-Revision", baseRevision.toString())
            if (!deviceLabel.isNullOrBlank()) put("X-Device-Label", deviceLabel)
            if (!idempotencyKey.isNullOrBlank()) put("X-Idempotency-Key", idempotencyKey)
        }
        val response = try {
            api.rawRequest("PUT", "/backup", body = payload, headers = headers)
        } catch (e: SocialApiException) {
            throw mapException(e)
        }
        if (response.status !in 200..299) throw errorFrom(response)
        val dto = try {
            json.decodeFromString<BackupMetadataDto>(response.body.toString(Charsets.UTF_8))
        } catch (_: Throwable) {
            throw BackupException(
                BackupErrorKind.SERVER,
                "The server had a problem. The cloud copy did not change.",
            )
        }
        return metadataFrom(dto)
    }

    override suspend fun download(): BackupDownload {
        val response = try {
            api.rawRequest("GET", "/backup/download")
        } catch (e: SocialApiException) {
            throw mapException(e)
        }
        if (response.status !in 200..299) throw errorFrom(response)
        val revision = response.headers["x-backup-revision"]?.toIntOrNull() ?: 0
        val sha = response.headers["x-backup-sha256"].orEmpty()
        return BackupDownload(
            payload = response.body,
            revision = revision,
            sha256 = sha,
            updatedAt = response.headers["x-backup-updated-at"].orEmpty(),
            deviceLabel = response.headers["x-device-label"]?.takeIf { it.isNotBlank() },
        )
    }

    override suspend fun delete() {
        val response = try {
            api.rawRequest("DELETE", "/backup")
        } catch (e: SocialApiException) {
            throw mapException(e)
        }
        if (response.status !in 200..299) throw errorFrom(response)
    }
}
