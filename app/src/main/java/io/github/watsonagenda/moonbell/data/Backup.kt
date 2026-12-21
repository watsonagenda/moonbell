package io.github.watsonagenda.moonbell.data

import android.content.Context
import android.net.Uri
import java.io.IOException

/** Local-only file backup. Nothing here reaches the network. */
object Backup {
    const val MIME_TYPE = "application/json"
    private const val MAX_BYTES = 2L * 1024L * 1024L

    suspend fun create(
        context: Context,
        repository: SettingsRepository,
        uri: Uri,
        appVersion: String,
    ): Result<Unit> = runCatching {
        val payload = repository.backupPayload(System.currentTimeMillis(), appVersion)
        val bytes = payload.encodeToByteArray()
        if (bytes.size > MAX_BYTES) {
            throw BackupFormatException("Backup is too large")
        }
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(bytes)
            // The SAF destination may sit on removable storage; a killed
            // process mid-write must not leave a truncated backup behind.
            // Sync before declaring success so the result matches disk.
            (stream as? java.io.FileOutputStream)?.fd?.sync()
        } ?: throw IOException("Backup destination is unavailable")
    }

    suspend fun read(context: Context, uri: Uri): Result<BackupSnapshot> = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.readBytes()
        } ?: throw IOException("Backup file is unavailable")
        if (bytes.size > MAX_BYTES) {
            throw BackupFormatException("Backup is too large")
        }
        BackupCodec.decode(bytes.decodeToString())
    }

    suspend fun restore(repository: SettingsRepository, snapshot: BackupSnapshot): Result<Unit> =
        runCatching {
            repository.restore(snapshot)
        }
}
