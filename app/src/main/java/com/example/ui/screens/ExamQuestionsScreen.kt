package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.CloudExam
import com.example.data.remote.CloudQuestion
import com.example.ui.components.MetadataChip
import com.example.ui.viewmodel.CloudUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamQuestionsScreen(
  exam: CloudExam?,
  questionsState: CloudUiState<List<CloudQuestion>>,
  onStartExam: (String) -> Unit,
  onAddQuestion: (
    examId: String,
    prompt: String,
    options: List<String>,
    correctIndex: Int,
    explanation: String,
    nextOrderIndex: Int,
    published: Boolean,
  ) -> Unit,
  onUpdateQuestion: (CloudQuestion) -> Unit,
  onDeleteQuestion: (examId: String, questionId: String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showEditorDialog by remember { mutableStateOf(false) }
  var editingQuestion by remember { mutableStateOf<CloudQuestion?>(null) }

  val questions = (questionsState as? CloudUiState.Success)?.data ?: emptyList()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = { Text(exam?.title ?: "Exam Questions") },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("questions_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (exam != null && questions.isNotEmpty()) {
            TextButton(
              onClick = { onStartExam(exam.id) },
              modifier = Modifier.testTag("start_exam_from_questions_button"),
            ) {
              Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(stringResource(R.string.take_exam_button))
            }
          }
        },
      )
    },
    floatingActionButton = {
      if (exam != null) {
        FloatingActionButton(
          onClick = {
            editingQuestion = null
            showEditorDialog = true
          },
          modifier = Modifier.testTag("add_custom_question_fab"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = "Add custom question")
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      if (exam == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      } else {
        LazyColumn(
          modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item {
            Card(
              shape = MaterialTheme.shapes.medium,
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Surface(
                  shape = MaterialTheme.shapes.small,
                  color = MaterialTheme.colorScheme.secondaryContainer,
                  modifier = Modifier.size(44.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Rounded.PictureAsPdf,
                      contentDescription = "PDF source",
                      tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                  }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text(
                    text = exam.pdfFileName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetadataChip(text = "${exam.pdfPageCount} pages")
                    MetadataChip(text = exam.difficulty)
                    MetadataChip(
                      text = if (exam.durationMinutes > 0L) "${exam.durationMinutes} min" else "Untimed",
                    )
                  }
                }
              }
            }
          }

          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Published Questions (${questions.size})",
                style = MaterialTheme.typography.titleLarge,
              )
              if (questions.isNotEmpty()) {
                Button(
                  onClick = { onStartExam(exam.id) },
                  modifier = Modifier.height(48.dp).testTag("take_exam_primary_button"),
                ) {
                  Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Preview Exam")
                }
              }
            }
          }

          when (questionsState) {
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
                Text(
                  text = questionsState.message,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }

            is CloudUiState.Success -> {
              itemsIndexed(questions, key = { _, q -> q.id }) { idx, question ->
                CloudQuestionBankCard(
                  index = idx,
                  question = question,
                  onEditClick = {
                    editingQuestion = question
                    showEditorDialog = true
                  },
                  onDeleteClick = { onDeleteQuestion(exam.id, question.id) },
                )
              }
            }
          }

          item { Spacer(modifier = Modifier.height(80.dp)) }
        }
      }
    }
  }

  if (showEditorDialog && exam != null) {
    CloudQuestionEditorDialog(
      existing = editingQuestion,
      onDismiss = { showEditorDialog = false },
      onSave = { prompt, options, correctIndex, explanation ->
        val current = editingQuestion
        if (current != null) {
          onUpdateQuestion(
            current.copy(
              prompt = prompt,
              options = options,
              correctIndex = correctIndex.toLong(),
              explanation = explanation,
            )
          )
        } else {
          onAddQuestion(
            exam.id,
            prompt,
            options,
            correctIndex,
            explanation,
            questions.size,
            exam.published,
          )
        }
        showEditorDialog = false
      },
    )
  }
}

@Composable
private fun CloudQuestionBankCard(
  index: Int,
  question: CloudQuestion,
  onEditClick: () -> Unit,
  onDeleteClick: () -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Surface(
          shape = MaterialTheme.shapes.extraSmall,
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Text(
            text = "Q${index + 1}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }

        Row {
          IconButton(onClick = onEditClick) {
            Icon(Icons.Outlined.Edit, contentDescription = "Edit question ${index + 1}")
          }
          IconButton(onClick = onDeleteClick) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete question ${index + 1}")
          }
        }
      }

      Text(
        text = question.prompt,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
      )

      val correctIdx = question.correctIndex.toInt()
      question.options.forEachIndexed { optIdx, optionText ->
        val isCorrect = optIdx == correctIdx
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (isCorrect) {
            Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = "Correct option",
              tint = MaterialTheme.colorScheme.tertiary,
              modifier = Modifier.size(16.dp),
            )
          } else {
            Spacer(modifier = Modifier.size(16.dp))
          }
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "${'A' + optIdx}. $optionText",
            style = MaterialTheme.typography.bodySmall,
            color =
              if (isCorrect) MaterialTheme.colorScheme.tertiary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (isCorrect) FontWeight.SemiBold else FontWeight.Normal,
          )
        }
      }

      if (question.explanation.isNotBlank()) {
        Text(
          text = question.explanation,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun CloudQuestionEditorDialog(
  existing: CloudQuestion?,
  onDismiss: () -> Unit,
  onSave: (prompt: String, options: List<String>, correctIndex: Int, explanation: String) -> Unit,
) {
  var prompt by remember { mutableStateOf(existing?.prompt.orEmpty()) }
  var explanation by remember { mutableStateOf(existing?.explanation.orEmpty()) }
  val options =
    remember {
      mutableStateListOf<String>().apply {
        val seed = existing?.options?.takeIf { it.size >= 2 } ?: listOf("", "", "", "")
        addAll(seed)
      }
    }
  var correctIndex by remember { mutableIntStateOf(existing?.correctIndex?.toInt() ?: 0) }
  var validationError by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existing == null) "Add Question" else "Edit Question") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = prompt,
          onValueChange = { prompt = it },
          label = { Text("Question Prompt") },
          modifier = Modifier.fillMaxWidth(),
          minLines = 2,
        )

        Text("Options (tap radio to mark correct):", style = MaterialTheme.typography.labelLarge)
        options.forEachIndexed { idx, value ->
          Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(
              selected = correctIndex == idx,
              onClick = { correctIndex = idx },
            )
            OutlinedTextField(
              value = value,
              onValueChange = { options[idx] = it },
              label = { Text("Option ${'A' + idx}") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
          }
        }

        if (options.size < 4) {
          OutlinedButton(onClick = { options.add("") }) {
            Text("Add Option")
          }
        }

        OutlinedTextField(
          value = explanation,
          onValueChange = { explanation = it },
          label = { Text("Explanation (optional)") },
          modifier = Modifier.fillMaxWidth(),
        )

        validationError?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val nonBlankOptions = options.map { it.trim() }.filter { it.isNotEmpty() }
          if (prompt.isBlank()) {
            validationError = "Please enter a question prompt."
            return@Button
          }
          if (nonBlankOptions.size < 2) {
            validationError = "Please provide at least 2 answer options."
            return@Button
          }
          val safeCorrect = correctIndex.coerceIn(0, nonBlankOptions.lastIndex)
          onSave(prompt.trim(), nonBlankOptions, safeCorrect, explanation.trim())
        },
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
