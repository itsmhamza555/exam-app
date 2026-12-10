package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DifficultyLevel
import com.example.data.remote.CloudExam
import com.example.data.remote.CloudSubmission
import com.example.data.remote.UserProfile
import com.example.ui.components.MetadataChip
import com.example.ui.viewmodel.CloudUiState

@Composable
fun ExamsLibraryScreen(
  examsState: CloudUiState<List<CloudExam>>,
  submissions: List<CloudSubmission>,
  isTeacherAccount: Boolean,
  previewAsStudent: Boolean,
  userProfile: UserProfile?,
  searchQuery: String,
  selectedDifficulty: String?,
  onTogglePreviewStudent: () -> Unit,
  onEditProfileClick: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onSelectDifficulty: (String?) -> Unit,
  onUploadPdfClick: () -> Unit,
  onTakeExamClick: (String) -> Unit,
  onInspectQuestionsClick: (String) -> Unit,
  onDeleteExam: (CloudExam) -> Unit,
  modifier: Modifier = Modifier,
) {
  val isManagingEnabled = isTeacherAccount && !previewAsStudent
  var pendingDeleteExam by remember { mutableStateOf<CloudExam?>(null) }

  val allExams = (examsState as? CloudUiState.Success)?.data ?: emptyList()
  val filteredExams =
    remember(allExams, searchQuery, selectedDifficulty) {
      val q = searchQuery.trim().lowercase()
      allExams.filter { exam ->
        val matchesQuery =
          q.isEmpty() ||
            exam.title.lowercase().contains(q) ||
            exam.pdfFileName.lowercase().contains(q)
        val matchesDifficulty =
          selectedDifficulty == null ||
            exam.difficulty.equals(selectedDifficulty, ignoreCase = true)
        matchesQuery && matchesDifficulty
      }
    }

  val bestScoresByExam =
    remember(submissions) {
      submissions.groupBy { it.examId }.mapValues { (_, list) ->
        list.maxOfOrNull { it.percentage.toInt() } ?: 0
      }
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      if (isTeacherAccount) {
        item {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color =
              if (previewAsStudent) MaterialTheme.colorScheme.secondaryContainer
              else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector =
                    if (previewAsStudent) Icons.Rounded.Visibility else Icons.Rounded.School,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Column {
                  Text(
                    text = if (previewAsStudent) "Previewing Student View" else "Teacher Mode (${com.example.data.remote.CloudExamRepository.PRIMARY_TEACHER_EMAIL})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text =
                      if (previewAsStudent) "Only the Take Exam option is shown to students"
                      else "Upload PDFs, add questions, and export student grades",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Switch(
                checked = previewAsStudent,
                onCheckedChange = { onTogglePreviewStudent() },
                modifier = Modifier.testTag("preview_as_student_switch"),
              )
            }
          }
        }
      } else if (userProfile != null) {
        item {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Person,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                )
                Column {
                  Text(
                    text = userProfile.fullName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "Roll No: ${userProfile.rollNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              IconButton(
                onClick = onEditProfileClick,
                modifier = Modifier.testTag("edit_student_profile_button"),
              ) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit Name or Roll Number")
              }
            }
          }
        }
      }

      item {
        HeroStudyBanner(
          isManagingEnabled = isManagingEnabled,
          onUploadPdfClick = onUploadPdfClick,
        )
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth().testTag("search_exams_input"),
            placeholder = { Text("Search published exams or PDFs...") },
            leadingIcon = {
              Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = "Search",
              )
            },
            trailingIcon = {
              AnimatedVisibility(visible = searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchQueryChange("") }) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                  )
                }
              }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
          )

          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
              FilterChip(
                selected = selectedDifficulty == null,
                onClick = { onSelectDifficulty(null) },
                label = { Text("All Levels") },
                modifier = Modifier.testTag("filter_all"),
              )
            }
            items(DifficultyLevel.entries) { level ->
              FilterChip(
                selected = selectedDifficulty == level.label,
                onClick = { onSelectDifficulty(level.label) },
                label = { Text(level.label) },
                modifier = Modifier.testTag("filter_${level.label.lowercase()}"),
              )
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
            text = "Published Exams",
            style = MaterialTheme.typography.headlineSmall,
          )
          Text(
            text = "${filteredExams.size} ${if (filteredExams.size == 1) "exam" else "exams"}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      when (examsState) {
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
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.errorContainer,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = examsState.message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        }

        is CloudUiState.Success -> {
          if (filteredExams.isEmpty()) {
            item {
              EmptyExamsCard(
                hasFilter = searchQuery.isNotBlank() || selectedDifficulty != null,
                isManagingEnabled = isManagingEnabled,
                onUploadPdfClick = onUploadPdfClick,
              )
            }
          } else {
            items(filteredExams, key = { it.id }) { exam ->
              ExamLibraryCard(
                exam = exam,
                isManagingEnabled = isManagingEnabled,
                bestScorePercent = bestScoresByExam[exam.id],
                onTakeExamClick = { onTakeExamClick(exam.id) },
                onInspectQuestionsClick = { onInspectQuestionsClick(exam.id) },
                onDeleteClick = { pendingDeleteExam = exam },
              )
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(72.dp)) }
    }
  }

  pendingDeleteExam?.let { examToDelete ->
    AlertDialog(
      onDismissRequest = { pendingDeleteExam = null },
      title = { Text("Delete Exam?") },
      text = {
        Text("Remove \"${examToDelete.title}\" from online exams? Existing student score records will be kept.")
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteExam(examToDelete)
            pendingDeleteExam = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteExam = null }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun HeroStudyBanner(
  isManagingEnabled: Boolean,
  onUploadPdfClick: () -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
  ) {
    Box(modifier = Modifier.fillMaxWidth()) {
      Image(
        painter = painterResource(id = R.drawable.img_hero_study),
        contentDescription = "Study desk and exam cards illustration",
        modifier = Modifier.matchParentSize(),
        contentScale = ContentScale.Crop,
        alpha = 0.28f,
      )
      Box(
        modifier =
          Modifier.matchParentSize()
            .background(
              Brush.horizontalGradient(
                colors =
                  listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.94f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                  )
              )
            )
      )

      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = MaterialTheme.shapes.extraSmall,
          color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = if (isManagingEnabled) Icons.Rounded.AutoAwesome else Icons.Rounded.School,
              contentDescription = null,
              tint = Color(0xFFFCD34D),
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = if (isManagingEnabled) "TEACHER EXAM STUDIO" else "STUDENT EXAM PORTAL",
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFFFDE68A),
              fontWeight = FontWeight.Bold,
            )
          }
        }

        Text(
          text =
            if (isManagingEnabled) "Publish PDF Exams for Your Class"
            else "Ready for Your Next Online Exam?",
          style = MaterialTheme.typography.headlineMedium,
          color = Color.White,
        )

        Text(
          text =
            if (isManagingEnabled) {
              "Upload course PDFs to generate questions, refine the question bank, and share timed exams instantly with students."
            } else {
              "Select an exam published by your teacher below. Your countdown timer starts when you begin and your final score is calculated immediately."
            },
          style = MaterialTheme.typography.bodyMedium,
          color = Color.White.copy(alpha = 0.85f),
        )

        if (isManagingEnabled) {
          Spacer(modifier = Modifier.height(4.dp))
          Button(
            onClick = onUploadPdfClick,
            modifier = Modifier.height(48.dp).testTag("upload_pdf_cta_button"),
            shape = MaterialTheme.shapes.medium,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = Color.White,
              ),
          ) {
            Icon(
              imageVector = Icons.Rounded.UploadFile,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.upload_pdf_cta),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ExamLibraryCard(
  exam: CloudExam,
  isManagingEnabled: Boolean,
  bestScorePercent: Int?,
  onTakeExamClick: () -> Unit,
  onInspectQuestionsClick: () -> Unit,
  onDeleteClick: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth().testTag("exam_card_${exam.id}"),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
      ) {
        Surface(
          modifier = Modifier.size(46.dp),
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Description,
              contentDescription = "PDF Source",
              tint = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.size(24.dp),
            )
          }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(
            text = exam.title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${exam.pdfFileName} · ${exam.pdfPageCount}p",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (isManagingEnabled) {
          IconButton(
            onClick = onDeleteClick,
            modifier = Modifier.testTag("delete_exam_${exam.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = "Delete exam ${exam.title}",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        MetadataChip(text = "${exam.questionCount} Qs")
        MetadataChip(text = exam.difficulty)
        MetadataChip(
          text =
            if (exam.durationMinutes > 0L) "${exam.durationMinutes} min" else "Untimed",
        )
        if (bestScorePercent != null) {
          Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color = MaterialTheme.colorScheme.tertiaryContainer,
          ) {
            Text(
              text = "Best $bestScorePercent%",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (isManagingEnabled) {
          OutlinedButton(
            onClick = onInspectQuestionsClick,
            modifier = Modifier.weight(1f).height(48.dp).testTag("inspect_questions_${exam.id}"),
            shape = MaterialTheme.shapes.medium,
          ) {
            Icon(
              imageVector = Icons.Outlined.EditNote,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.review_questions_button))
          }
        }

        Button(
          onClick = onTakeExamClick,
          enabled = exam.questionCount > 0L,
          modifier =
            Modifier.weight(if (isManagingEnabled) 1.3f else 1f)
              .height(48.dp)
              .testTag("take_exam_button_${exam.id}"),
          shape = MaterialTheme.shapes.medium,
        ) {
          Icon(
            imageVector = if (exam.durationMinutes > 0L) Icons.Rounded.Timer else Icons.Rounded.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.take_exam_button))
        }
      }
    }
  }
}

@Composable
private fun EmptyExamsCard(
  hasFilter: Boolean,
  isManagingEnabled: Boolean,
  onUploadPdfClick: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_empty_exams),
        contentDescription = "No exams found illustration",
        modifier = Modifier.fillMaxWidth().height(160.dp).clip(MaterialTheme.shapes.medium),
        contentScale = ContentScale.Fit,
      )
      Text(
        text = if (hasFilter) "No Matching Exams" else "No Exams Published Yet",
        style = MaterialTheme.typography.titleLarge,
      )
      Text(
        text =
          when {
            hasFilter -> "Try clearing your search or difficulty filter to see all published exams."
            isManagingEnabled ->
              "Upload a PDF textbook chapter or lecture slides to generate and publish your first online exam."
            else -> "Your teacher hasn't published any exams yet. Check back soon."
          },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (!hasFilter && isManagingEnabled) {
        Button(
          onClick = onUploadPdfClick,
          modifier = Modifier.height(48.dp),
        ) {
          Text(stringResource(R.string.select_pdf_button))
        }
      }
    }
  }
}
