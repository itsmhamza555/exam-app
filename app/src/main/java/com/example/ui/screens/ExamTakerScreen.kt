package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.formatDurationSeconds
import com.example.ui.viewmodel.CloudExamSessionUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamTakerScreen(
  uiState: CloudExamSessionUiState,
  onSelectAnswer: (String, Int) -> Unit,
  onClearAnswer: (String) -> Unit,
  onToggleFlag: (String) -> Unit,
  onSelectQuestionIndex: (Int) -> Unit,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  onSubmitExam: () -> Unit,
  onRetakeExam: () -> Unit,
  onExitToLibrary: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showSubmitDialog by remember { mutableStateOf(false) }
  var showExitDialog by remember { mutableStateOf(false) }

  val scoreResult = uiState.submittedScoreResult

  BackHandler(enabled = scoreResult == null) {
    showExitDialog = true
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      if (scoreResult != null) {
        TopAppBar(
          title = { Text("Exam Results") },
          navigationIcon = {
            IconButton(
              onClick = onExitToLibrary,
              modifier = Modifier.testTag("results_back_button"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Exams")
            }
          },
        )
      } else {
        TopAppBar(
          title = {
            Column {
              Text(
                text = uiState.exam?.title ?: "Exam",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (uiState.totalQuestions > 0) {
                Text(
                  text = "Question ${uiState.currentIndex + 1} of ${uiState.totalQuestions}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          },
          navigationIcon = {
            IconButton(
              onClick = { showExitDialog = true },
              modifier = Modifier.testTag("exam_exit_button"),
            ) {
              Icon(Icons.Rounded.Close, contentDescription = "Exit exam")
            }
          },
          actions = {
            val isTimed = uiState.remainingSeconds != null
            val timeText =
              uiState.remainingSeconds?.let { formatDurationSeconds(it) }
                ?: formatDurationSeconds(uiState.elapsedSeconds)
            val isUrgent = uiState.remainingSeconds != null && uiState.remainingSeconds <= 60L
            Surface(
              shape = MaterialTheme.shapes.small,
              color =
                if (isUrgent) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.padding(end = 12.dp).testTag("countdown_timer_badge"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Timer,
                  contentDescription = if (isTimed) "Countdown timer" else "Elapsed time",
                  tint =
                    if (isUrgent) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = if (isTimed) "$timeText left" else timeText,
                  style = MaterialTheme.typography.labelMedium,
                  color =
                    if (isUrgent) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          },
        )
      }
    },
    bottomBar = {
      if (scoreResult == null && !uiState.isLoading && uiState.currentQuestion != null) {
        Surface(
          tonalElevation = 3.dp,
          shadowElevation = 4.dp,
          color = MaterialTheme.colorScheme.surface,
        ) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedButton(
              onClick = onPrevious,
              enabled = uiState.currentIndex > 0,
              modifier = Modifier.weight(1f).height(48.dp).testTag("prev_question_button"),
              shape = MaterialTheme.shapes.medium,
            ) {
              Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Previous")
            }

            val isLast = uiState.currentIndex >= uiState.totalQuestions - 1
            if (isLast) {
              Button(
                onClick = { showSubmitDialog = true },
                enabled = !uiState.isSubmitting,
                modifier = Modifier.weight(1.3f).height(48.dp).testTag("submit_exam_button"),
                shape = MaterialTheme.shapes.medium,
                colors =
                  ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
              ) {
                Icon(Icons.Rounded.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.submit_exam_button))
              }
            } else {
              Button(
                onClick = onNext,
                modifier = Modifier.weight(1.3f).height(48.dp).testTag("next_question_button"),
                shape = MaterialTheme.shapes.medium,
              ) {
                Text("Next")
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
              }
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      when {
        scoreResult != null -> {
          ExamResultContent(
            scoreResult = scoreResult,
            uploadWarning = uiState.submissionSaveError,
            onRetakeExam = onRetakeExam,
            onBackToLibrary = onExitToLibrary,
          )
        }

        uiState.isLoading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }

        uiState.errorMessage != null -> {
          Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(uiState.errorMessage, color = MaterialTheme.colorScheme.error)
          }
        }

        else -> {
          val question = uiState.currentQuestion ?: return@Box
          val ordered = uiState.questions
          val selectedIndex = uiState.selectedAnswers[question.id]
          val isFlagged = question.id in uiState.flaggedQuestionIds
          val isLowTime = uiState.remainingSeconds != null && uiState.remainingSeconds <= 60L

          Column(
            modifier =
              Modifier.widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            AnimatedVisibility(visible = isLowTime) {
              Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "Less than 1 minute remaining — exam will auto-submit at 00:00.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "${uiState.answeredCount} of ${uiState.totalQuestions} answered",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                uiState.remainingSeconds?.let { rem ->
                  val total = (uiState.totalDurationSeconds ?: rem).coerceAtLeast(1L)
                  val pct = ((rem * 100L) / total).toInt()
                  Text(
                    text = "$pct% time left",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              LinearProgressIndicator(
                progress = {
                  if (uiState.totalQuestions == 0) 0f
                  else (uiState.answeredCount.toFloat() / uiState.totalQuestions.toFloat())
                },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
              )
            }

            // Question Navigator Strip
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              contentPadding = PaddingValues(vertical = 2.dp),
            ) {
              itemsIndexed(ordered) { idx, q ->
                val isCurrent = idx == uiState.currentIndex
                val isAnswered = uiState.selectedAnswers.containsKey(q.id)
                val qFlagged = q.id in uiState.flaggedQuestionIds

                val containerColor =
                  when {
                    isCurrent -> MaterialTheme.colorScheme.primary
                    qFlagged -> MaterialTheme.colorScheme.secondaryContainer
                    isAnswered -> MaterialTheme.colorScheme.tertiaryContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                  }
                val textColor =
                  when {
                    isCurrent -> MaterialTheme.colorScheme.onPrimary
                    qFlagged -> MaterialTheme.colorScheme.onSecondaryContainer
                    isAnswered -> MaterialTheme.colorScheme.onTertiaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                  }

                Surface(
                  modifier =
                    Modifier.size(48.dp)
                      .clip(MaterialTheme.shapes.small)
                      .clickable { onSelectQuestionIndex(idx) }
                      .testTag("question_nav_pill_$idx"),
                  shape = MaterialTheme.shapes.small,
                  color = containerColor,
                  border =
                    if (isCurrent) BorderStroke(2.dp, MaterialTheme.colorScheme.secondary)
                    else null,
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = "${idx + 1}",
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      color = textColor,
                    )
                  }
                }
              }
            }

            // Question Prompt + Flag Toggle
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surfaceContainerLowest,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
              tonalElevation = 1.dp,
            ) {
              Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "QUESTION ${uiState.currentIndex + 1}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                  )

                  TextButton(
                    onClick = { onToggleFlag(question.id) },
                    modifier = Modifier.testTag("flag_question_button"),
                  ) {
                    Icon(
                      imageVector = if (isFlagged) Icons.Rounded.Flag else Icons.Outlined.Flag,
                      contentDescription =
                        if (isFlagged) "Unflag question" else "Flag question for review",
                      tint =
                        if (isFlagged) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = if (isFlagged) "Flagged" else "Flag",
                      color =
                        if (isFlagged) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }

                Text(
                  text = question.prompt,
                  style = MaterialTheme.typography.titleLarge,
                )
              }
            }

            // Answer Options
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              question.options.forEachIndexed { optIdx, optionText ->
                val isSelected = selectedIndex == optIdx
                Surface(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(MaterialTheme.shapes.medium)
                      .clickable(role = Role.RadioButton) { onSelectAnswer(question.id, optIdx) }
                      .testTag("answer_option_$optIdx"),
                  shape = MaterialTheme.shapes.medium,
                  color =
                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                    else MaterialTheme.colorScheme.surfaceContainerLowest,
                  border =
                    BorderStroke(
                      width = if (isSelected) 2.dp else 1.dp,
                      color =
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                    ),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Box(
                      modifier =
                        Modifier.size(32.dp)
                          .clip(CircleShape)
                          .background(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                          ),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = "${'A' + optIdx}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color =
                          if (isSelected) MaterialTheme.colorScheme.onPrimary
                          else MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                      text = optionText,
                      style = MaterialTheme.typography.bodyLarge,
                      fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                      modifier = Modifier.weight(1f),
                    )
                    RadioButton(
                      selected = isSelected,
                      onClick = null,
                    )
                  }
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (selectedIndex != null) {
                TextButton(
                  onClick = { onClearAnswer(question.id) },
                  modifier = Modifier.testTag("clear_answer_button"),
                ) {
                  Text("Clear selection")
                }
              } else {
                Spacer(modifier = Modifier.width(1.dp))
              }

              TextButton(
                onClick = { showSubmitDialog = true },
                modifier = Modifier.testTag("finish_early_button"),
              ) {
                Text("Submit Exam (${uiState.answeredCount}/${uiState.totalQuestions})")
              }
            }
          }
        }
      }
    }
  }

  if (showSubmitDialog) {
    val unanswered = (uiState.totalQuestions - uiState.answeredCount).coerceAtLeast(0)
    val flagged = uiState.flaggedQuestionIds.size
    AlertDialog(
      onDismissRequest = { showSubmitDialog = false },
      title = { Text("Submit Exam?") },
      text = {
        val summary = buildString {
          append("You answered ${uiState.answeredCount} of ${uiState.totalQuestions} questions.")
          if (unanswered > 0) append("\n• $unanswered unanswered")
          if (flagged > 0) append("\n• $flagged flagged for review")
        }
        Text(summary)
      },
      confirmButton = {
        Button(
          onClick = {
            showSubmitDialog = false
            onSubmitExam()
          },
          modifier = Modifier.testTag("confirm_submit_dialog_button"),
        ) {
          Text("Submit Now")
        }
      },
      dismissButton = {
        TextButton(onClick = { showSubmitDialog = false }) { Text("Keep Reviewing") }
      },
    )
  }

  if (showExitDialog) {
    AlertDialog(
      onDismissRequest = { showExitDialog = false },
      title = { Text("Exit Exam?") },
      text = { Text("Your current answers will not be graded if you leave before submitting.") },
      confirmButton = {
        Button(
          onClick = {
            showExitDialog = false
            onExitToLibrary()
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text("Exit")
        }
      },
      dismissButton = {
        TextButton(onClick = { showExitDialog = false }) { Text("Resume Exam") }
      },
    )
  }
}
