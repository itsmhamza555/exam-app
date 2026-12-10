package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.remote.CloudSubmission
import com.example.data.remote.UserProfile
import com.example.ui.components.formatDurationSeconds
import com.example.ui.viewmodel.CloudUiState
import java.text.DateFormat

@Composable
fun HistoryScreen(
  submissionsState: CloudUiState<List<CloudSubmission>>,
  userProfile: UserProfile?,
  onEditProfileClick: () -> Unit,
  onOpenSubmission: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val submissions = (submissionsState as? CloudUiState.Success)?.data ?: emptyList()

  val averagePercent =
    remember(submissions) {
      if (submissions.isEmpty()) 0
      else submissions.sumOf { it.percentage.toInt() } / submissions.size
    }

  val bestPercent =
    remember(submissions) {
      submissions.maxOfOrNull { it.percentage.toInt() } ?: 0
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            Text(
              text = "My Scores",
              style = MaterialTheme.typography.headlineMedium,
            )
            Text(
              text =
                userProfile?.let { "${it.fullName} · Roll No: ${it.rollNumber}" }
                  ?: "Your completed online exams and score history.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (userProfile != null) {
            IconButton(onClick = onEditProfileClick) {
              Icon(Icons.Outlined.Edit, contentDescription = "Edit student profile")
            }
          }
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          StatTile(
            label = "Completed",
            value = "${submissions.size}",
            icon = Icons.Rounded.HistoryEdu,
            modifier = Modifier.weight(1f),
          )
          StatTile(
            label = "Average",
            value = "$averagePercent%",
            icon = Icons.Rounded.Assessment,
            modifier = Modifier.weight(1f),
          )
          StatTile(
            label = "Best Score",
            value = "$bestPercent%",
            icon = Icons.Rounded.EmojiEvents,
            modifier = Modifier.weight(1f),
          )
        }
      }

      item {
        Text(
          text = "Submission Log",
          style = MaterialTheme.typography.titleLarge,
        )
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
            Text(
              text = submissionsState.message,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }

        is CloudUiState.Success -> {
          if (submissions.isEmpty()) {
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
                  Text("No Submitted Exams Yet", style = MaterialTheme.typography.titleMedium)
                  Text(
                    text = "Take a published exam from the Exams tab to record your score.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          } else {
            items(submissions, key = { it.id }) { sub ->
              AttemptHistoryCard(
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
private fun StatTile(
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
private fun AttemptHistoryCard(
  submission: CloudSubmission,
  onClick: () -> Unit,
) {
  val percent = submission.percentage.toInt()
  val passed = submission.passed
  val formattedDate =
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
        .testTag("attempt_card_${submission.id}"),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = MaterialTheme.shapes.small,
        color =
          if (passed) MaterialTheme.colorScheme.tertiaryContainer
          else MaterialTheme.colorScheme.secondaryContainer,
      ) {
        Text(
          text = "$percent%",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color =
            if (passed) MaterialTheme.colorScheme.onTertiaryContainer
            else MaterialTheme.colorScheme.onSecondaryContainer,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
      }

      Spacer(modifier = Modifier.width(14.dp))

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = submission.examTitle,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text =
            "${submission.score}/${submission.totalQuestions} correct · Grade ${submission.gradeLetter} · ${formatDurationSeconds(submission.elapsedSeconds)}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = formattedDate,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = "Review submission",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
