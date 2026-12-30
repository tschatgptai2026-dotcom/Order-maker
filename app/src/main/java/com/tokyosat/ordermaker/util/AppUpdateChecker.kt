package com.tokyosat.ordermaker.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

sealed class UpdateCheckOutcome {
    data class UpdateAvailable(
        val versionName: String,
        val versionCode: Int,
        val apkUrl: String,
        val notes: String
    ) : UpdateCheckOutcome()

    data class UpToDate(val currentVersionName: String) : UpdateCheckOutcome()
    data class OpenDirectLink(val url: String) : UpdateCheckOutcome()
}

object AppUpdateChecker {

    /**
     * Converts a Google Drive share link to a direct download link for JSON metadata.
     */
    fun normalizeDriveDownloadUrl(rawUrl: String): String {
        val url = rawUrl.trim()
        val fileMatch = Regex("drive\\.google\\.com/file/d/([a-zA-Z0-9_-]+)").find(url)
        if (fileMatch != null) {
            return "https://drive.google.com/uc?export=download&id=${fileMatch.groupValues[1]}"
        }
        val openMatch = Regex("drive\\.google\\.com/open\\?id=([a-zA-Z0-9_-]+)").find(url)
        if (openMatch != null) {
            return "https://drive.google.com/uc?export=download&id=${openMatch.groupValues[1]}"
        }
        return url
    }

    /**
     * Checks an Admin-configured link for a newer APK release.
     * Supports:
     * 1) A Google Drive / web JSON file:
     *    {"versionCode": 3, "versionName": "1.2.0", "apkUrl": "https://...", "notes": "Updated prices"}
     * 2) A direct APK / Google Drive download link (opens directly in browser).
     */
    fun checkForUpdate(
        rawUrl: String,
        currentVersionCode: Int,
        currentVersionName: String
    ): UpdateCheckOutcome {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("No app update link is set yet. Ask Admin to set it in Settings.")
        }

        // If it looks like a direct APK download URL (not JSON), open directly
        if (trimmed.lowercase().endsWith(".apk")) {
            return UpdateCheckOutcome.OpenDirectLink(trimmed)
        }

        val fetchUrl = normalizeDriveDownloadUrl(trimmed)
        val (body, contentType) = fetchBody(fetchUrl, maxRedirects = 6)

        // If the link points directly to a binary APK file, open the original URL in browser
        if (contentType.contains("vnd.android.package-archive") ||
            (body.size >= 4 && body[0] == 0x50.toByte() && body[1] == 0x4B.toByte())
        ) {
            return UpdateCheckOutcome.OpenDirectLink(trimmed)
        }

        val text = body.toString(Charsets.UTF_8).trimStart('\uFEFF').trim()
        if (text.startsWith("{")) {
            val json = JSONObject(text)
            val remoteCode = json.optInt("versionCode", 0)
            val remoteName = json.optString("versionName", remoteCode.toString())
            val apkUrl = json.optString("apkUrl", "").trim()
            val notes = json.optString("notes", "").trim()
            if (apkUrl.isEmpty()) {
                throw IOException("Update file is missing 'apkUrl'.")
            }
            return if (remoteCode > currentVersionCode) {
                UpdateCheckOutcome.UpdateAvailable(
                    versionName = remoteName,
                    versionCode = remoteCode,
                    apkUrl = apkUrl,
                    notes = notes
                )
            } else {
                UpdateCheckOutcome.UpToDate(currentVersionName)
            }
        }

        // If it's a Google Drive HTML confirmation/viewer page for an APK, open it in browser
        if (trimmed.contains("drive.google.com", ignoreCase = true) ||
            trimmed.contains("github.com", ignoreCase = true)
        ) {
            return UpdateCheckOutcome.OpenDirectLink(trimmed)
        }

        throw IOException("Could not read update info from the link. Please check sharing settings ('Anyone with the link').")
    }

    fun openDownloadInBrowser(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun fetchBody(urlString: String, maxRedirects: Int): Pair<ByteArray, String> {
        var currentUrl = urlString
        repeat(maxRedirects + 1) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = false
                requestMethod = "GET"
                setRequestProperty("User-Agent", "OrderMakerAndroid")
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location")
                        ?: throw IOException("Redirect missing location (HTTP $code)")
                    currentUrl = URL(URL(currentUrl), loc).toString()
                } else if (code in 200..299) {
                    val ct = conn.contentType?.lowercase().orEmpty()
                    // Only read up to 64 KB so a huge APK file isn't downloaded into RAM just to check its type
                    val data = conn.inputStream.use { stream ->
                        val buffer = ByteArray(4096)
                        val out = java.io.ByteArrayOutputStream()
                        var total = 0
                        while (total < 65_536) {
                            val read = stream.read(buffer)
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                            total += read
                        }
                        out.toByteArray()
                    }
                    return data to ct
                } else {
                    throw IOException("Server returned HTTP $code. Check the Google Drive link.")
                }
            } finally {
                conn.disconnect()
            }
        }
        throw IOException("Too many redirects while checking for update.")
    }
}
