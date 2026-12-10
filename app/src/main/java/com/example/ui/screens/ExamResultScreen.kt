package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AttemptAnswerRecord
import com.example.data.remote.CloudSubmission
import com.example.domain.scoring.ExamScoreResult
import com.example.ui.components.formatDurationSeconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamResultScreen(
  submission: CloudSubmission?,
  showStudentIdentity: Boolean,
  onRetakeExam: ((String) -> Unit)?,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scoreResult =
    remember(submission) {
      submission?.let { s ->
        val records = s.toAnswerRecords()
        val incorrect =
          records.count { it.selectedIndex != null && it.selectedIndex != it.correctIndex }
        val unanswered = records.count { it.selectedIndex == null }
        val total = s.totalQuestions.toInt()
        val percentage = s.percentage.toInt()
        val summary =
          when {
            total == 0 -> "No questions were graded."
            percentage >= 90 -> "Outstanding mastery across this material."
            percentage >= 70 -> "Solid pass — review any missed explanations below."
            percentage >= 50 -> "Good start — revisit the highlighted concepts and try again."
            else -> "Keep practicing — focus on the explanations for each question."
          }
        ExamScoreResult(
          examId = 0L,
          examTitle = s.examTitle,
          pdfFileName = "",
          correctCount = s.score.toInt(),
          incorrectCount = incorrect,
          unansweredCount = unanswered,
          totalQuestions = total,
          percentage = percentage,
          gradeLetter = s.gradeLetter,
          passed = s.passed,
          performanceSummary = summary,
          elapsedSeconds = s.elapsedSeconds,
          autoSubmittedByTimer = s.autoSubmittedByTimer,
          isSampleGenerated = false,
          questionResults = records,
        )
      }
    }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = { Text("Exam Results") },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("results_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      if (scoreResult == null || submission == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text("Loading exam results...")
        }
      } else {
        val studentBadge =
          if (showStudentIdentity) {
            "${submission.studentName} · Roll No: ${submission.rollNumber}"
          } else null
        ExamResultContent(
          scoreResult = scoreResult,
          studentBadge = studentBadge,
          uploadWarning = null,
          onRetakeExam = onRetakeExam?.let { cb -> { cb(submission.examId) } },
          onBackToLibrary = onBack,
        )
      }
    }
  }
}

@Composable
fun ExamResultContent(
  scoreResult: ExamScoreResult,
  studentBadge: String? = null,
  uploadWarning: String? = null,
  onRetakeExam: (() -> Unit)?,
  onBackToLibrary: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier.widthIn(max = 680.dp).fillMaxSize().testTag("exam_result_content"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    if (!studentBadge.isNullOrBlank()) {
      item {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Person,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = studentBadge,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      }
    }

    if (!uploadWarning.isNullOrBlank()) {
      item {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.errorContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.WarningAmber,
              contentDescription = "Warning",
              tint = MaterialTheme.colorScheme.error,
            )
            Text(
              text = uploadWarning,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
            )
          }
        }
      }
    }

    if (scoreResult.autoSubmittedByTimer) {
      item {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.errorContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth().testTag("timer_expired_banner"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.TimerOff,
              contentDescription = "Time expired",
              tint = MaterialTheme.colorScheme.error,
            )
            Text(
              text = "Time expired — your exam was automatically submitted and graded.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onErrorContainer,
              fontWeight = FontWeight.Medium,
            )
          }
        }
      }
    }

    item {
      ScoreSummaryCard(scoreResult = scoreResult)
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        BreakdownChip(
          label = "Correct",
          count = scoreResult.correctCount,
          containerColor = MaterialTheme.colorScheme.tertiaryContainer,
          contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
          modifier = Modifier.weight(1f),
        )
        BreakdownChip(
          label = "Incorrect",
          count = scoreResult.incorrectCount,
          containerColor = MaterialTheme.colorScheme.errorContainer,
          contentColor = MaterialTheme.colorScheme.onErrorContainer,
          modifier = Modifier.weight(1f),
        )
        BreakdownChip(
          label = "Skipped",
          count = scoreResult.unansweredCount,
          containerColor = MaterialTheme.colorScheme.surfaceVariant,
          contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.weight(1f),
        )
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedButton(
          onClick = onBackToLibrary,
          modifier = Modifier.weight(1f).height(48.dp).testTag("back_to_library_button"),
          shape = MaterialTheme.shapes.medium,
        ) {
          Text(if (onRetakeExam != null) stringResource(R.string.back_to_library_button) else "Done")
        }
        if (onRetakeExam != null) {
          Button(
            onClick = onRetakeExam,
            modifier = Modifier.weight(1f).height(48.dp).testTag("retake_exam_button"),
            shape = MaterialTheme.shapes.medium,
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.retake_exam_button))
          }
        }
      }
    }

    item {
      Text(
        text = "Answer Review",
        style = MaterialTheme.typography.headlineSmall,
      )
    }

    itemsIndexed(scoreResult.questionResults) { index, record ->
      AnswerReviewCard(index = index, record = record)
    }

    item { Spacer(modifier = Modifier.height(24.dp)) }
  }
}

@Composable
private fun BreakdownChip(
  label: String,
  count: Int,
  containerColor: androidx.compose.ui.graphics.Color,
  contentColor: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = containerColor,
  ) {
    Column(
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = "$count",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = contentColor,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor,
      )
    }
  }
}

@Composable
private fun ScoreSummaryCard(scoreResult: ExamScoreResult) {
  val ringTrack = MaterialTheme.colorScheme.surfaceVariant
  val ringColor =
    if (scoreResult.passed) MaterialTheme.colorScheme.tertiary
    else MaterialTheme.colorScheme.secondary

  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier.fillMaxWidth().testTag("final_score_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(20.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      Box(
        modifier = Modifier.size(108.dp),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val strokeWidth = 10.dp.toPx()
          drawArc(
            color = ringTrack,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
          )
          drawArc(
            color = ringColor,
            startAngle = -90f,
            sweepAngle = (scoreResult.percentage / 100f) * 360f,
            useCenter = false,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
          )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = "${scoreResult.percentage}%",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag("final_score_percentage"),
          )
          Text(
            text = "${scoreResult.correctCount}/${scoreResult.totalQuestions}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color =
              if (scoreResult.passed) MaterialTheme.colorScheme.tertiaryContainer
              else MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Text(
              text = if (scoreResult.passed) "Passed" else "Needs Review",
              style = MaterialTheme.typography.labelSmall,
              color =
                if (scoreResult.passed) MaterialTheme.colorScheme.onTertiaryContainer
                else MaterialTheme.colorScheme.onSecondaryContainer,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
          Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Text(
              text = "Grade ${scoreResult.gradeLetter}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
        Text(
          text = scoreResult.examTitle,
          style = MaterialTheme.typography.titleLarge,
        )
        Text(
          text = scoreResult.performanceSummary,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "Completed in ${formatDurationSeconds(scoreResult.elapsedSeconds)}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun AnswerReviewCard(
  index: Int,
  record: AttemptAnswerRecord,
) {
  val isCorrect = record.selectedIndex == record.correctIndex
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (isCorrect) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
          else MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
      ),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Question ${index + 1}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = if (isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
            contentDescription = if (isCorrect) "Correct" else "Incorrect",
            tint = if (isCorrect) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text =
              when {
                isCorrect -> "Correct"
                record.selectedIndex == null -> "Unanswered"
                else -> "Incorrect"
              },
            style = MaterialTheme.typography.labelMedium,
            color = if (isCorrect) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Bold,
          )
        }
      }

      Text(
        text = record.questionPrompt,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
      )

      val yourAnswer =
        record.selectedIndex?.let { idx -> record.options.getOrNull(idx) } ?: "No answer selected"
      val correctAnswer = record.options.getOrNull(record.correctIndex) ?: ""

      Text(
        text = "Your answer: $yourAnswer",
        style = MaterialTheme.typography.bodySmall,
        color = if (isCorrect) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
      )

      if (!isCorrect) {
        Text(
          text = "Correct answer: $correctAnswer",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.tertiary,
          fontWeight = FontWeight.SemiBold,
        )
      }

      if (record.explanation.isNotBlank()) {
        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        ) {
          Text(
            text = record.explanation,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(10.dp),
          )
        }
      }
    }
  }
}
