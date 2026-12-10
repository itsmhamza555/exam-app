package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSetupScreen(
  initialName: String,
  userEmail: String,
  isSaving: Boolean,
  errorMessage: String?,
  onSaveProfile: (fullName: String, rollNumber: String) -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var fullName by remember(initialName) { mutableStateOf(initialName) }
  var rollNumber by remember { mutableStateOf("") }
  var validationError by remember { mutableStateOf<String?>(null) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = { Text("Student Registration") },
        actions = {
          IconButton(
            onClick = onSignOut,
            modifier = Modifier.testTag("profile_sign_out_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Logout,
              contentDescription = "Sign out",
            )
          }
        },
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier =
          Modifier.widthIn(max = 520.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Complete Your Student Profile",
            style = MaterialTheme.typography.headlineMedium,
          )
          Text(
            text =
              "Your name and roll number will appear on your exam submissions and your teacher's downloadable gradebook.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            if (userEmail.isNotBlank()) {
              Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant,
              ) {
                Text(
                  text = "Signed in as $userEmail",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                )
              }
            }

            OutlinedTextField(
              value = fullName,
              onValueChange = {
                fullName = it
                validationError = null
              },
              label = { Text("Full Name") },
              placeholder = { Text("e.g., Ayesha Khan") },
              leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
              shape = MaterialTheme.shapes.medium,
            )

            OutlinedTextField(
              value = rollNumber,
              onValueChange = {
                rollNumber = it
                validationError = null
              },
              label = { Text("Roll Number / Student ID") },
              placeholder = { Text("e.g., CS-2025-042") },
              leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("profile_roll_input"),
              shape = MaterialTheme.shapes.medium,
            )

            val shownError = validationError ?: errorMessage
            if (!shownError.isNullOrBlank()) {
              Text(
                text = shownError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }

            Button(
              onClick = {
                val trimmedName = fullName.trim()
                val trimmedRoll = rollNumber.trim()
                when {
                  trimmedName.isEmpty() -> validationError = "Please enter your full name."
                  trimmedRoll.isEmpty() -> validationError = "Please enter your roll number."
                  else -> onSaveProfile(trimmedName, trimmedRoll)
                }
              },
              enabled = !isSaving,
              modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_profile_button"),
              shape = MaterialTheme.shapes.medium,
            ) {
              if (isSaving) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  color = MaterialTheme.colorScheme.onPrimary,
                  strokeWidth = 2.5.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Saving Profile...")
              } else {
                Icon(Icons.Rounded.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Continue to Exams")
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun EditStudentProfileDialog(
  initialName: String,
  initialRollNumber: String,
  onDismiss: () -> Unit,
  onSave: (fullName: String, rollNumber: String) -> Unit,
) {
  var fullName by remember(initialName) { mutableStateOf(initialName) }
  var rollNumber by remember(initialRollNumber) { mutableStateOf(initialRollNumber) }
  var validationError by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Student Details") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = fullName,
          onValueChange = {
            fullName = it
            validationError = null
          },
          label = { Text("Full Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("edit_profile_name_input"),
        )
        OutlinedTextField(
          value = rollNumber,
          onValueChange = {
            rollNumber = it
            validationError = null
          },
          label = { Text("Roll Number") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("edit_profile_roll_input"),
        )
        validationError?.let {
          Text(
            text = it,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Medium,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val n = fullName.trim()
          val r = rollNumber.trim()
          when {
            n.isEmpty() -> validationError = "Full name is required."
            r.isEmpty() -> validationError = "Roll number is required."
            else -> onSave(n, r)
          }
        },
        modifier = Modifier.testTag("confirm_edit_profile_button"),
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      Row {
        TextButton(onClick = onDismiss) { Text("Cancel") }
      }
    },
  )
}
