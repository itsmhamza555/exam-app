package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DifficultyLevel
import com.example.data.local.QuestionStyle
import com.example.ui.components.PdfThumbnailPreview
import com.example.ui.viewmodel.CloudGenerationState
import com.example.ui.viewmodel.CloudPdfImportState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UploadGenerateScreen(
  pdfImportState: CloudPdfImportState,
  generationState: CloudGenerationState,
  onPdfPicked: (Uri) -> Unit,
  onGenerateExam: (
    title: String,
    questionCount: Int,
    difficulty: DifficultyLevel,
    questionStyle: QuestionStyle,
    durationMinutes: Int,
  ) -> Unit,
  onExamGenerated: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var examTitle by remember { mutableStateOf("") }
  var questionCount by remember { mutableIntStateOf(6) }
  var difficulty by remember { mutableStateOf(DifficultyLevel.MEDIUM) }
  var questionStyle by remember { mutableStateOf(QuestionStyle.MIXED) }
  var durationMinutes by remember { mutableIntStateOf(10) }

  val pdfLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument(),
      onResult = { uri ->
        if (uri != null) {
          onPdfPicked(uri)
        }
      },
    )

  LaunchedEffect(pdfImportState) {
    if (pdfImportState is CloudPdfImportState.Ready && examTitle.isBlank()) {
      examTitle =
        pdfImportState.metadata.displayName
          .substringBeforeLast('.')
          .replace('_', ' ')
          .replace('-', ' ')
    }
  }

  LaunchedEffect(generationState) {
    if (generationState is CloudGenerationState.Success) {
      onExamGenerated(generationState.examId)
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = { Text("Create & Publish Exam") },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("upload_back_button")) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Back",
            )
          }
        },
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.widthIn(max = 640.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Step 1: PDF Picker Card
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "1. Select PDF Study Material",
              style = MaterialTheme.typography.titleMedium,
            )

            when (pdfImportState) {
              is CloudPdfImportState.Idle -> {
                Text(
                  text =
                    "Pick any PDF textbook chapter, lecture slides, or worksheet. Questions will be generated from your PDF and published online for your students.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                  onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                  modifier = Modifier.fillMaxWidth().height(50.dp).testTag("select_pdf_button"),
                  shape = MaterialTheme.shapes.medium,
                ) {
                  Icon(Icons.Rounded.UploadFile, contentDescription = null)
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(stringResource(R.string.select_pdf_button))
                }
              }

              is CloudPdfImportState.Importing -> {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                  Text("Reading PDF pages and rendering preview...")
                }
              }

              is CloudPdfImportState.Ready -> {
                PdfThumbnailPreview(
                  thumbnailPath = pdfImportState.metadata.thumbnailPath,
                  fileName = pdfImportState.metadata.displayName,
                  pageCount = pdfImportState.metadata.pageCount,
                  sizeBytes = pdfImportState.metadata.sizeBytes,
                )
                OutlinedButton(
                  onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("change_pdf_button"),
                ) {
                  Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("Choose Different PDF")
                }
              }

              is CloudPdfImportState.Error -> {
                Text(
                  text = pdfImportState.message,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.error,
                )
                Button(
                  onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("select_pdf_button"),
                ) {
                  Text("Try Another PDF")
                }
              }
            }
          }
        }

        // Step 2: Configure Exam Parameters
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Text(
              text = "2. Exam Settings",
              style = MaterialTheme.typography.titleMedium,
            )

            OutlinedTextField(
              value = examTitle,
              onValueChange = { examTitle = it },
              label = { Text("Exam Title") },
              placeholder = { Text("e.g., Biology Chapter 4 Quiz") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("exam_title_input"),
              shape = MaterialTheme.shapes.medium,
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("Number of Questions", style = MaterialTheme.typography.titleSmall)
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 8, 10, 15).forEach { count ->
                  FilterChip(
                    selected = questionCount == count,
                    onClick = { questionCount = count },
                    label = { Text("$count Questions") },
                    modifier = Modifier.testTag("count_chip_$count"),
                  )
                }
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("Difficulty Level", style = MaterialTheme.typography.titleSmall)
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DifficultyLevel.entries.forEach { level ->
                  FilterChip(
                    selected = difficulty == level,
                    onClick = { difficulty = level },
                    label = { Text(level.label) },
                    modifier = Modifier.testTag("difficulty_chip_${level.name.lowercase()}"),
                  )
                }
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("Question Format", style = MaterialTheme.typography.titleSmall)
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuestionStyle.entries.forEach { style ->
                  FilterChip(
                    selected = questionStyle == style,
                    onClick = { questionStyle = style },
                    label = { Text(style.label) },
                    modifier = Modifier.testTag("style_chip_${style.name.lowercase()}"),
                  )
                }
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("Time Limit", style = MaterialTheme.typography.titleSmall)
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Untimed", 5 to "5 min", 10 to "10 min", 20 to "20 min", 30 to "30 min").forEach {
                  (mins, label) ->
                  FilterChip(
                    selected = durationMinutes == mins,
                    onClick = { durationMinutes = mins },
                    label = { Text(label) },
                    modifier = Modifier.testTag("duration_chip_$mins"),
                  )
                }
              }
            }
          }
        }

        AnimatedVisibility(visible = generationState is CloudGenerationState.Error) {
          val err = (generationState as? CloudGenerationState.Error)?.message.orEmpty()
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = err,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(14.dp),
            )
          }
        }

        val isReady = pdfImportState is CloudPdfImportState.Ready
        val isGenerating = generationState is CloudGenerationState.Generating

        Button(
          onClick = {
            onGenerateExam(
              examTitle,
              questionCount,
              difficulty,
              questionStyle,
              durationMinutes,
            )
          },
          enabled = isReady && !isGenerating,
          modifier = Modifier.fillMaxWidth().height(54.dp).testTag("generate_exam_button"),
          shape = MaterialTheme.shapes.medium,
        ) {
          if (isGenerating) {
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              color = MaterialTheme.colorScheme.onPrimary,
              strokeWidth = 2.5.dp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text("Generating & Publishing Exam...")
          } else {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.generate_exam_button))
          }
        }

        Spacer(modifier = Modifier.height(24.dp))
      }
    }
  }
}
