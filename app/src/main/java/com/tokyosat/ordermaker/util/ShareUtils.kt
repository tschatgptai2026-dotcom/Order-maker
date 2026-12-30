package com.tokyosat.ordermaker.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

object ShareUtils {
    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun sharePdf(context: Context, file: File, orderNumber: String) =
        shareFile(context, file, "application/pdf", "Share Order $orderNumber PDF")

    fun shareJpeg(context: Context, file: File, orderNumber: String) =
        shareFile(context, file, "image/jpeg", "Share Order $orderNumber JPEG")

    fun shareCsv(context: Context, file: File, title: String = "Share CSV") =
        shareFile(context, file, "text/csv", title)

    fun shareZip(context: Context, file: File) =
        shareFile(context, file, "application/zip", "Share Backup ZIP")
}
