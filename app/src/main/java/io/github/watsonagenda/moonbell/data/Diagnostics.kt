package io.github.watsonagenda.moonbell.data

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Opt-in, local-only diagnostics. Nothing here ever touches the network:
 * the log is appended to a user-chosen folder (or an app-private folder),
 * and only leaves the phone when the user explicitly shares it.
 */
object Diagnostics {
    private const val PREFS = "moonbell_diagnostics"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_TREE_URI = "tree_uri"
    private const val FILE_NAME = "moonbell-log.txt"
    private const val MAX_BYTES = 1_500_000

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun treeUri(context: Context): Uri? =
        prefs(context).getString(KEY_TREE_URI, null)?.let(Uri::parse)

    fun setTreeUri(context: Context, uri: Uri?) {
        prefs(context).edit().putString(KEY_TREE_URI, uri?.toString()).apply()
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
    }

    /** Display name of the chosen folder, or null when using the app-private folder. */
    fun locationLabel(context: Context): String? = treeUri(context)?.let { uri ->
        runCatching { DocumentFile.fromTreeUri(context, uri)?.name }.getOrNull()
    }

    fun log(context: Context, tag: String, message: String) {
        if (!isEnabled(context)) return
        val timestamp = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(ZonedDateTime.now())
        val line = "$timestamp $tag: $message\n"
        synchronized(this) {
            runCatching { append(context, line) }
        }
    }

    fun logError(context: Context, tag: String, throwable: Throwable) {
        log(context, tag, "ERROR ${throwable.javaClass.simpleName}: ${throwable.message}")
    }

    /** Local-only capability snapshot: explains why an island/live card may not show. */
    fun logCapabilities(context: Context) {
        if (!isEnabled(context)) return
        val promoted = runCatching {
            Build.VERSION.SDK_INT >= 36 &&
                context.getSystemService(NotificationManager::class.java)
                    .canPostPromotedNotifications()
        }.getOrDefault(false)
        val focusProtocol = runCatching {
            Settings.System.getInt(context.contentResolver, "notification_focus_protocol", 0)
        }.getOrDefault(0)
        val canShowFocus = runCatching {
            context.contentResolver.call(
                Uri.parse("content://miui.statusbar.notification.public"),
                "canShowFocus",
                null,
                Bundle().apply { putString("package", context.packageName) },
            )?.getBoolean("canShowFocus", false) == true
        }.getOrDefault(false)
        log(
            context,
            "Capabilities",
            "sdk=${Build.VERSION.SDK_INT} manufacturer=${Build.MANUFACTURER} model=${Build.MODEL} " +
                "promoted=$promoted focusProtocol=$focusProtocol canShowFocus=$canShowFocus",
        )
    }

    fun snapshot(context: Context): String = runCatching { readAll(context) }.getOrDefault("")

    fun clear(context: Context) {
        synchronized(this) {
            runCatching {
                val uri = treeUri(context)
                if (uri != null) {
                    DocumentFile.fromTreeUri(context, uri)?.findFile(FILE_NAME)?.delete()
                } else {
                    privateFile(context).delete()
                }
            }
        }
    }

    /** Writes a copy into cache and opens the system share sheet. */
    fun share(
        context: Context,
        subject: String = "Moonbell diagnostics",
        message: String = "",
    ): Boolean {
        return shareText(context, snapshot(context), subject, message)
    }

    /**
     * Writes already-generated [text] into cache and opens the system share
     * sheet. Shared with the soak report so both exports behave identically.
     */
    fun shareText(
        context: Context,
        text: String,
        subject: String = "Moonbell diagnostics",
        message: String = "",
        fileName: String = "moonbell-log.txt",
    ): Boolean {
        if (text.isBlank()) return false
        return runCatching {
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            val file = File(dir, fileName).apply { writeText(text) }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                if (message.isNotBlank()) putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        }.getOrDefault(false)
    }

    private fun append(context: Context, line: String) {
        val uri = treeUri(context)
        if (uri != null) {
            val directory = DocumentFile.fromTreeUri(context, uri)
            val document = directory?.findFile(FILE_NAME)
                ?: directory?.createFile("text/plain", FILE_NAME)
            if (document != null) {
                val resolver = context.contentResolver
                if (document.length() > MAX_BYTES) {
                    val tail = readDocument(context, document.uri).takeLast(MAX_BYTES / 2)
                    resolver.openOutputStream(document.uri, "wt")?.use { it.write(tail.toByteArray()) }
                }
                resolver.openOutputStream(document.uri, "wa")?.use { it.write(line.toByteArray()) }
                return
            }
        }
        val file = privateFile(context)
        file.parentFile?.mkdirs()
        if (file.exists() && file.length() > MAX_BYTES) {
            file.writeText(file.readText().takeLast(MAX_BYTES / 2))
        }
        file.appendText(line)
    }

    private fun readAll(context: Context): String {
        val uri = treeUri(context)
        if (uri != null) {
            val document = DocumentFile.fromTreeUri(context, uri)?.findFile(FILE_NAME)
            return document?.let { readDocument(context, it.uri) }.orEmpty()
        }
        val file = privateFile(context)
        return if (file.exists()) file.readText() else ""
    }

    private fun readDocument(context: Context, uri: Uri): String =
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()

    private fun privateFile(context: Context): File {
        val dir = context.getExternalFilesDir("logs") ?: File(context.filesDir, "logs")
        return File(dir, "moonbell.log")
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
