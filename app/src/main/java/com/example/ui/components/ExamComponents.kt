package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PdfThumbnailPreview(
  thumbnailPath: String,
  fileName: String,
  pageCount: Int,
  sizeBytes: Long,
  modifier: Modifier = Modifier,
) {
  val bitmap by
    produceState<Bitmap?>(initialValue = null, key1 = thumbnailPath) {
      value =
        if (thumbnailPath.isNotBlank()) {
          withContext(Dispatchers.IO) {
            val file = File(thumbnailPath)
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
          }
        } else {
          null
        }
    }

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
    tonalElevation = 1.dp,
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier
            .width(64.dp)
            .height(84.dp)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
      ) {
        val loaded = bitmap
        if (loaded != null) {
          Image(
            bitmap = loaded.asImageBitmap(),
            contentDescription = "First page preview of $fileName",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
          )
        } else {
          Icon(
            imageVector = Icons.Rounded.PictureAsPdf,
            contentDescription = "PDF document",
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(30.dp),
          )
        }
      }
      Spacer(modifier = Modifier.width(14.dp))
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = fileName,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          MetadataChip(text = "$pageCount ${if (pageCount == 1) "page" else "pages"}")
          MetadataChip(text = formatBytes(sizeBytes))
        }
      }
    }
  }
}

@Composable
fun MetadataChip(
  text: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.extraSmall,
    color = MaterialTheme.colorScheme.surfaceVariant,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
  }
}

fun formatBytes(bytes: Long): String {
  if (bytes <= 0L) return "PDF"
  val kb = bytes / 1024.0
  return if (kb < 1024.0) {
    "${kb.toInt().coerceAtLeast(1)} KB"
  } else {
    String.format(java.util.Locale.US, "%.1f MB", kb / 1024.0)
  }
}

fun formatDurationSeconds(seconds: Long): String {
  val safe = seconds.coerceAtLeast(0L)
  val mins = safe / 60L
  val secs = safe % 60L
  return String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
}
