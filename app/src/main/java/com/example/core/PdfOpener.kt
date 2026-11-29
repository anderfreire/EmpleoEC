package com.example.core

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PdfOpener @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun saveAndOpenPdf(fileName: String, bytes: ByteArray): Result<File> {
        return runCatching {
            val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
            val safeName = fileName.replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
            val file = File(dir, if (safeName.endsWith(".pdf")) safeName else "$safeName.pdf")
            file.writeBytes(bytes)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Abrir documento PDF").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            file
        }
    }
}
