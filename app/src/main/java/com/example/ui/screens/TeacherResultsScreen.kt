package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.remote.CloudExam
import com.example.data.remote.CloudSubmission
import com.example.domain.export.StudentResultsExporter
import com.example.ui.components.formatDurationSeconds
import com.example.ui.viewmodel.CloudUiState
import java.io.File
import java.io.FileOutputStream
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TeacherResultsScreen(
  submissionsState: CloudUiState<List<CloudSubmission>>,
  exams: List<CloudExam>,
  onOpenSubmission: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var searchQuery by remember { mutableStateOf("") }
  var selectedExamId by remember { mutableStateOf<String?>(null) }
  var isExporting by remember { mutableStateOf(false) }
  var showShareMenu by remember { mutableStateOf(false) }

  val allSubmissions = (submissionsState as? CloudUiState.Success)?.data ?: emptyList()

  val selectedExamTitle =
    remember(selectedExamId, exams, allSubmissions) {
      selectedExamId?.let { id ->
        exams.firstOrNull { it.id == id }?.title
          ?: allSubmissions.firstOrNull { it.examId == id }?.examTitle
          ?: "Selected Exam"
      } ?: "All Exams"
    }

  val examFilterOptions =
    remember(exams, allSubmissions) {
      val map = linkedMapOf<String, String>()
      exams.forEach { map[it.id] = it.title }
      allSubmissions.forEach { if (it.examId.isNotBlank() && it.examId !in map) map[it.examId] = it.examTitle }
      map.entries.map { it.key to it.value }
    }

  val filteredSubmissions =
    remember(allSubmissions, searchQuery, selectedExamId) {
      val q = searchQuery.trim().lowercase()
      allSubmissions.filter { sub ->
        val matchesExam = selectedExamId == null || sub.examId == selectedExamId
        val matchesQuery =
          q.isEmpty() ||
            sub.studentName.lowercase().contains(q) ||
            sub.rollNumber.lowercase().contains(q) ||
            sub.studentEmail.lowercase().contains(q) ||
            sub.examTitle.lowercase().contains(q)
        matchesExam && matchesQuery
      }
    }

  val averagePct =
    remember(filteredSubmissions) {
      if (filteredSubmissions.isEmpty()) 0
      else filteredSubmissions.sumOf { it.percentage.toInt() } / filteredSubmissions.size
    }
  val passRatePct =
    remember(filteredSubmissions) {
      if (filteredSubmissions.isEmpty()) 0
      else (filteredSubmissions.count { it.passed } * 100) / filteredSubmissions.size
    }

  val pdfCreateLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument("application/pdf"),
      onResult = { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
          isExporting = true
          val result =
            withContext(Dispatchers.IO) {
              runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                  StudentResultsExporter.writePdfReport(
                    outputStream = out,
                    examFilterTitle = selectedExamTitle,
                    submissions = filteredSubmissions,
                  )
                } ?: error("Unable to open destination file.")
              }
            }
          isExporting = false
          result.fold(
            onSuccess = {
              Toast.makeText(context, "PDF report downloaded.", Toast.LENGTH_SHORT).show()
            },
            onFailure = { err ->
              Toast.makeText(
                  context,
                  "PDF export failed: ${err.localizedMessage}",
                  Toast.LENGTH_LONG,
                )
                .show()
            },
          )
        }
      },
    )

  val excelCreateLauncher =
    rememberLauncherForActivityResult(
      contract =
        ActivityResultContracts.CreateDocument(
          "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        ),
      onResult = { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
          isExporting = true
          val result =
            withContext(Dispatchers.IO) {
              runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                  StudentResultsExporter.writeExcelWorkbook(
                    outputStream = out,
                    examFilterTitle = selectedExamTitle,
                    submissions = filteredSubmissions,
                  )
                } ?: error("Unable to open destination file.")
              }
            }
          isExporting = false
          result.fold(
            onSuccess = {
              Toast.makeText(context, "Excel (.xlsx) report downloaded.", Toast.LENGTH_SHORT).show()
            },
            onFailure = { err ->
              Toast.makeText(
                  context,
                  "Excel export failed: ${err.localizedMessage}",
                  Toast.LENGTH_LONG,
                )
                .show()
            },
          )
        }
      },
    )

  fun shareReport(asExcel: Boolean) {
    scope.launch {
      isExporting = true
      val res =
        withContext(Dispatchers.IO) {
          runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val ext = if (asExcel) "xlsx" else "pdf"
            val file = File(exportDir, "ExamForge_Results_$stamp.$ext")
            FileOutputStream(file).use { out ->
              if (asExcel) {
                StudentResultsExporter.writeExcelWorkbook(out, selectedExamTitle, filteredSubmissions)
              } else {
                StudentResultsExporter.writePdfReport(out, selectedExamTitle, filteredSubmissions)
              }
            }
            file
          }
        }
      isExporting = false
      res.fold(
        onSuccess = { file ->
          val uri =
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
          val mime =
            if (asExcel) "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            else "application/pdf"
          val sendIntent =
            Intent(Intent.ACTION_SEND).apply {
              type = mime
              putExtra(Intent.EXTRA_STREAM, uri)
              putExtra(Intent.EXTRA_SUBJECT, "ExamForge Student Results ($selectedExamTitle)")
              addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
          context.startActivity(Intent.createChooser(sendIntent, "Share Student Results"))
        },
        onFailure = { err ->
          Toast.makeText(context, "Share failed: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
        },
      )
    }
  }

  val fileDateSuffix = remember {
    SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Student Results & Export",
            style = MaterialTheme.typography.headlineMedium,
          )
          Text(
            text = "Review student names, roll numbers, and scores, or download your gradebook as PDF or Excel.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      item {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Export Gradebook ($selectedExamTitle)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
              Box {
                IconButton(
                  onClick = { showShareMenu = true },
                  enabled = filteredSubmissions.isNotEmpty() && !isExporting,
                  modifier = Modifier.testTag("share_results_menu_button"),
                ) {
                  Icon(Icons.Rounded.Share, contentDescription = "Share PDF or Excel")
                }
                DropdownMenu(
                  expanded = showShareMenu,
                  onDismissRequest = { showShareMenu = false },
                ) {
                  DropdownMenuItem(
                    text = { Text("Share PDF Report") },
                    leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null) },
                    onClick = {
                      showShareMenu = false
                      shareReport(asExcel = false)
                    },
                  )
                  DropdownMenuItem(
                    text = { Text("Share Excel (.xlsx)") },
                    leadingIcon = { Icon(Icons.Rounded.TableChart, contentDescription = null) },
                    onClick = {
                      showShareMenu = false
                      shareReport(asExcel = true)
                    },
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = {
                  pdfCreateLauncher.launch("ExamForge_Results_$fileDateSuffix.pdf")
                },
                enabled = filteredSubmissions.isNotEmpty() && !isExporting,
                modifier = Modifier.weight(1f).height(48.dp).testTag("download_pdf_button"),
                shape = MaterialTheme.shapes.medium,
              ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.export_pdf_button))
              }

              OutlinedButton(
                onClick = {
                  excelCreateLauncher.launch("ExamForge_Results_$fileDateSuffix.xlsx")
                },
                enabled = filteredSubmissions.isNotEmpty() && !isExporting,
                modifier = Modifier.weight(1f).height(48.dp).testTag("download_excel_button"),
                shape = MaterialTheme.shapes.medium,
                colors =
                  ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.primary
                  ),
              ) {
                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.export_excel_button))
              }
            }
          }
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          ResultsStatCard(
            label = "Submissions",
            value = "${filteredSubmissions.size}",
            icon = Icons.Rounded.Groups,
            modifier = Modifier.weight(1f),
          )
          ResultsStatCard(
            label = "Average",
            value = "$averagePct%",
            icon = Icons.Rounded.Assessment,
            modifier = Modifier.weight(1f),
          )
          ResultsStatCard(
            label = "Pass Rate",
            value = "$passRatePct%",
            icon = Icons.Rounded.Verified,
            modifier = Modifier.weight(1f),
          )
        }
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth().testTag("results_search_input"),
            placeholder = { Text("Search by student name, roll number, or exam...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search") },
            trailingIcon = {
              AnimatedVisibility(visible = searchQuery.isNotEmpty()) {
                IconButton(onClick = { searchQuery = "" }) {
                  Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                }
              }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
          )

          if (examFilterOptions.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              item {
                FilterChip(
                  selected = selectedExamId == null,
                  onClick = { selectedExamId = null },
                  label = { Text("All Exams") },
                  modifier = Modifier.testTag("results_filter_all"),
                )
              }
              items(examFilterOptions, key = { it.first }) { (examId, title) ->
                FilterChip(
                  selected = selectedExamId == examId,
                  onClick = {
                    selectedExamId = if (selectedExamId == examId) null else examId
                  },
                  label = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
              }
            }
          }
        }
      }

      when (submissionsState) {
        is CloudUiState.Loading -> {
          item {
            Box(
              modifier = Modifier.fillMaxWidth().padding(32.dp),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator()
            }
          }
        }

        is CloudUiState.Error -> {
          item {
            Card(
              shape = MaterialTheme.shapes.medium,
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            ) {
              Text(
                text = submissionsState.message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        }

        is CloudUiState.Success -> {
          if (filteredSubmissions.isEmpty()) {
            item {
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(24.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(32.dp),
                  )
                  Text("No Student Results Yet", style = MaterialTheme.typography.titleMedium)
                  Text(
                    text =
                      if (allSubmissions.isEmpty()) {
                        "Once students install the app and submit exams, their names, roll numbers, and scores will appear here."
                      } else {
                        "No submissions match your current search or exam filter."
                      },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          } else {
            items(filteredSubmissions, key = { it.id }) { sub ->
              StudentSubmissionRowCard(
                submission = sub,
                onClick = { onOpenSubmission(sub.id) },
              )
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(72.dp)) }
    }
  }
}

@Composable
private fun ResultsStatCard(
  label: String,
  value: String,
  icon: ImageVector,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = value,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun StudentSubmissionRowCard(
  submission: CloudSubmission,
  onClick: () -> Unit,
) {
  val dateStr =
    remember(submission.submittedAt) {
      submission.submittedAt?.toDate()?.let {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(it)
      } ?: "Just now"
    }

  Card(
    modifier =
      Modifier.fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .clickable(onClick = onClick)
        .testTag("teacher_submission_${submission.id}"),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = MaterialTheme.shapes.small,
        color =
          if (submission.passed) MaterialTheme.colorScheme.tertiaryContainer
          else MaterialTheme.colorScheme.secondaryContainer,
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = "${submission.percentage}%",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color =
              if (submission.passed) MaterialTheme.colorScheme.onTertiaryContainer
              else MaterialTheme.colorScheme.onSecondaryContainer,
          )
          Text(
            text = "Grade ${submission.gradeLetter}",
            style = MaterialTheme.typography.labelSmall,
            color =
              if (submission.passed) MaterialTheme.colorScheme.onTertiaryContainer
              else MaterialTheme.colorScheme.onSecondaryContainer,
          )
        }
      }

      Spacer(modifier = Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Text(
              text = submission.rollNumber.ifBlank { "N/A" },
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
          Text(
            text = submission.studentName.ifBlank { "Student" },
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Text(
          text = submission.examTitle,
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        Text(
          text =
            "${submission.score}/${submission.totalQuestions} · ${formatDurationSeconds(submission.elapsedSeconds)} · $dateStr",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = "View student answer sheet",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
