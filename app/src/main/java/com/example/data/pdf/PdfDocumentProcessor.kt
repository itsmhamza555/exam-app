package com.example.data.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ImportedPdfMetadata(
  val displayName: String,
  val localPath: String,
  val thumbnailPath: String,
  val pageCount: Int,
  val sizeBytes: Long,
)

class PdfDocumentProcessor(private val context: Context) {

  suspend fun importPdf(uri: Uri): Result<ImportedPdfMetadata> =
    withContext(Dispatchers.IO) {
      runCatching {
        val resolver = context.contentResolver
        var displayName = "Uploaded_Document.pdf"
        var reportedSize = 0L

        resolver.query(uri, null, null, null, null)?.use { cursor ->
          if (cursor.moveToFirst()) {
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx >= 0) {
              val queriedName = cursor.getString(nameIdx)
              if (!queriedName.isNullOrBlank()) {
                displayName = queriedName
              }
            }
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
              reportedSize = cursor.getLong(sizeIdx)
            }
          }
        }

        val pdfDir = File(context.filesDir, "pdfs").apply { mkdirs() }
        val fileToken = UUID.randomUUID().toString()
        val destFile = File(pdfDir, "$fileToken.pdf")

        resolver.openInputStream(uri)?.use { input ->
          FileOutputStream(destFile).use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("Unable to open selected PDF file.")

        val actualSize = if (reportedSize > 0L) reportedSize else destFile.length()
        if (actualSize <= 0L) {
          destFile.delete()
          throw IllegalArgumentException("The selected PDF file is empty.")
        }

        val thumbFile = File(pdfDir, "${fileToken}_thumb.png")
        var pageCount = 0
        var thumbSaved = false

        ParcelFileDescriptor.open(destFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
          PdfRenderer(pfd).use { renderer ->
            pageCount = renderer.pageCount
            if (pageCount <= 0) {
              throw IllegalArgumentException("This PDF contains zero readable pages.")
            }
            renderer.openPage(0).use { page ->
              val targetWidth = 420
              val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
              val targetHeight = (targetWidth * aspect).toInt().coerceIn(240, 680)
              val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
              val canvas = Canvas(bitmap)
              canvas.drawColor(Color.WHITE)
              page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
              FileOutputStream(thumbFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
              }
              bitmap.recycle()
              thumbSaved = true
            }
          }
        }

        ImportedPdfMetadata(
          displayName = displayName,
          localPath = destFile.absolutePath,
          thumbnailPath = if (thumbSaved) thumbFile.absolutePath else "",
          pageCount = pageCount,
          sizeBytes = actualSize,
        )
      }
    }
}
