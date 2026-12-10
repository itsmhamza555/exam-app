package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.ai.GeminiPdfQuestionGenerator
import com.example.data.pdf.PdfDocumentProcessor
import com.example.data.remote.CloudExamRepository
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.signOut
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.EditStudentProfileDialog
import com.example.ui.screens.ExamQuestionsScreen
import com.example.ui.screens.ExamResultScreen
import com.example.ui.screens.ExamTakerScreen
import com.example.ui.screens.ExamsLibraryScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.TeacherResultsScreen
import com.example.ui.screens.UploadGenerateScreen
import com.example.ui.theme.ExamForgeTheme
import com.example.ui.viewmodel.CloudExamSessionViewModel
import com.example.ui.viewmodel.CloudPortalViewModel
import com.example.ui.viewmodel.CloudUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

object Routes {
  const val EXAMS_LIBRARY = "exams_library"
  const val TEACHER_RESULTS = "teacher_results"
  const val HISTORY = "history"
  const val UPLOAD_GENERATE = "upload_generate"
  const val EXAM_QUESTIONS = "exam_questions/{examId}"
  const val EXAM_TAKER = "exam_taker/{examId}"
  const val EXAM_RESULT = "exam_result/{submissionId}"

  fun examQuestions(examId: String) = "exam_questions/$examId"

  fun examTaker(examId: String) = "exam_taker/$examId"

  fun examResult(submissionId: String) = "exam_result/$submissionId"
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    setContent {
      ExamForgeTheme {
        ExamForgeRoot()
      }
    }
  }
}

@Composable
fun ExamForgeRoot() {
  val context = LocalContext.current
  val credentialManager = remember { CredentialManager.create(context) }
  val scope = rememberCoroutineScope()
  val currentUser by
    Firebase.auth.authStateFlow().collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

  val user = currentUser
  if (user == null) {
    AuthScreen(
      credentialManager = credentialManager,
      onSignedIn = {},
    )
  } else {
    key(user.uid) {
      SignedInExamPortal(
        user = user,
        onSignOut = {
          signOut(credentialManager = credentialManager, scope = scope)
        },
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SignedInExamPortal(
  user: FirebaseUser,
  onSignOut: () -> Unit,
) {
  val resolvedEmail =
    remember(user.uid, user.email) {
      user.email?.takeIf { it.isNotBlank() }
        ?: user.providerData.firstNotNullOfOrNull { it.email?.takeIf { e -> e.isNotBlank() } }.orEmpty()
    }
  val resolvedEmailVerified =
    remember(user.uid, user.isEmailVerified) {
      user.isEmailVerified ||
        user.providerData.any { it.providerId == "google.com" && !it.email.isNullOrBlank() }
    }

  val portalViewModel: CloudPortalViewModel =
    viewModel(
      key = "portal_${user.uid}",
      factory =
        viewModelFactory {
          initializer {
            val app = checkNotNull(this[APPLICATION_KEY])
            CloudPortalViewModel(
              repository = CloudExamRepository(app),
              pdfProcessor = PdfDocumentProcessor(app),
              aiGenerator = GeminiPdfQuestionGenerator(),
              currentUserId = user.uid,
              userEmail = resolvedEmail,
              isEmailVerified = resolvedEmailVerified,
              initialDisplayName = user.displayName.orEmpty(),
            )
          }
        },
    )

  val roleResolved by portalViewModel.roleResolved.collectAsStateWithLifecycle()
  val isTeacherAccount by portalViewModel.isTeacherAccount.collectAsStateWithLifecycle()
  val previewAsStudent by portalViewModel.previewAsStudent.collectAsStateWithLifecycle()
  val userProfileState by portalViewModel.userProfileState.collectAsStateWithLifecycle()
  val examsState by portalViewModel.examsState.collectAsStateWithLifecycle()
  val submissionsState by portalViewModel.submissionsState.collectAsStateWithLifecycle()
  val searchQuery by portalViewModel.searchQuery.collectAsStateWithLifecycle()
  val difficultyFilter by portalViewModel.difficultyFilter.collectAsStateWithLifecycle()
  val pdfImportState by portalViewModel.pdfImportState.collectAsStateWithLifecycle()
  val generationState by portalViewModel.generationState.collectAsStateWithLifecycle()
  val actionError by portalViewModel.actionError.collectAsStateWithLifecycle()

  var isSavingProfile by remember { mutableStateOf(false) }
  var showEditProfileDialog by remember { mutableStateOf(false) }

  if (!roleResolved || userProfileState is CloudUiState.Loading) {
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
      Box(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          CircularProgressIndicator()
          Text("Loading your ExamForge workspace...")
        }
      }
    }
    return
  }

  val userProfile = (userProfileState as? CloudUiState.Success)?.data
  if (!isTeacherAccount && userProfile == null && userProfileState is CloudUiState.Success) {
    ProfileSetupScreen(
      initialName = user.displayName.orEmpty(),
      userEmail = resolvedEmail,
      isSaving = isSavingProfile,
      errorMessage = actionError,
      onSaveProfile = { name, roll ->
        portalViewModel.clearActionError()
        isSavingProfile = true
        portalViewModel.saveProfile(fullName = name, rollNumber = roll) {
          isSavingProfile = false
        }
      },
      onSignOut = onSignOut,
    )
    LaunchedEffect(actionError) {
      if (actionError != null) {
        isSavingProfile = false
      }
    }
    return
  }

  val isManagingEnabled = isTeacherAccount && !previewAsStudent
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(actionError) {
    val msg = actionError
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      portalViewModel.clearActionError()
    }
  }

  LaunchedEffect(isManagingEnabled, currentRoute) {
    if (!isManagingEnabled && currentRoute == Routes.TEACHER_RESULTS) {
      navController.navigate(Routes.EXAMS_LIBRARY) {
        popUpTo(Routes.EXAMS_LIBRARY) { inclusive = false }
        launchSingleTop = true
      }
    }
  }

  val isTopLevelTab =
    currentRoute == Routes.EXAMS_LIBRARY ||
      currentRoute == Routes.TEACHER_RESULTS ||
      currentRoute == Routes.HISTORY

  val examsList = (examsState as? CloudUiState.Success)?.data ?: emptyList()
  val submissionsList = (submissionsState as? CloudUiState.Success)?.data ?: emptyList()

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 600.dp

    Row(modifier = Modifier.fillMaxSize()) {
      if (useNavigationRail && isTopLevelTab) {
        NavigationRail(
          header = {
            if (isManagingEnabled) {
              FloatingActionButton(
                onClick = {
                  portalViewModel.clearPdfSelection()
                  navController.navigate(Routes.UPLOAD_GENERATE)
                },
                modifier = Modifier.padding(top = 8.dp).testTag("rail_upload_pdf_fab"),
              ) {
                Icon(Icons.Rounded.Add, contentDescription = "Upload PDF")
              }
            }
          },
        ) {
          NavigationRailItem(
            selected = currentRoute == Routes.EXAMS_LIBRARY,
            onClick = {
              navController.navigate(Routes.EXAMS_LIBRARY) {
                popUpTo(Routes.EXAMS_LIBRARY) { inclusive = false }
                launchSingleTop = true
              }
            },
            icon = {
              Icon(
                if (currentRoute == Routes.EXAMS_LIBRARY) Icons.AutoMirrored.Rounded.LibraryBooks
                else Icons.AutoMirrored.Outlined.LibraryBooks,
                contentDescription = stringResource(R.string.nav_library),
              )
            },
            label = { Text(stringResource(R.string.nav_library)) },
            modifier = Modifier.testTag("nav_exams_tab"),
          )

          if (isManagingEnabled) {
            NavigationRailItem(
              selected = currentRoute == Routes.TEACHER_RESULTS,
              onClick = {
                navController.navigate(Routes.TEACHER_RESULTS) {
                  popUpTo(Routes.EXAMS_LIBRARY) { inclusive = false }
                  launchSingleTop = true
                }
              },
              icon = {
                Icon(
                  if (currentRoute == Routes.TEACHER_RESULTS) Icons.Rounded.Assessment
                  else Icons.Outlined.Assessment,
                  contentDescription = stringResource(R.string.nav_results),
                )
              },
              label = { Text(stringResource(R.string.nav_results)) },
              modifier = Modifier.testTag("nav_results_tab"),
            )
          } else {
            NavigationRailItem(
              selected = currentRoute == Routes.HISTORY,
              onClick = {
                navController.navigate(Routes.HISTORY) {
                  popUpTo(Routes.EXAMS_LIBRARY) { inclusive = false }
                  launchSingleTop = true
                }
              },
              icon = {
                Icon(
                  if (currentRoute == Routes.HISTORY) Icons.Rounded.History
                  else Icons.Outlined.History,
                  contentDescription = stringResource(R.string.nav_history),
                )
              },
              label = { Text(stringResource(R.string.nav_history)) },
              modifier = Modifier.testTag("nav_history_tab"),
            )
          }
        }
      }

      Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
          if (isTopLevelTab) {
            CenterAlignedTopAppBar(
              title = {
                Text(
                  text = stringResource(R.string.app_name),
                  style = MaterialTheme.typography.headlineMedium,
                )
              },
              actions = {
                IconButton(
                  onClick = onSignOut,
                  modifier = Modifier.testTag("sign_out_button"),
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = "Sign out",
                  )
                }
              },
            )
          }
        },
        bottomBar = {
          if (!useNavigationRail && isTopLevelTab) {
            NavigationBar(windowInsets = WindowInsets.navigationBars) {
              NavigationBarItem(
                selected = currentRoute == Routes.EXAMS_LIBRARY,
                onClick = {
                  navController.navigate(Routes.EXAMS_LIBRARY) {
                    popUpTo(Routes.EXAMS_LIBRARY) { inclusive = false }
                    launchSingleTop = true
                  }
                },
                icon = {
                  Icon(
                    if (currentRoute == Routes.EXAMS_LIBRARY) Icons.AutoMirrored.Rounded.LibraryBooks
                    else Icons.AutoMirrored.Outlined.LibraryBooks,
                    contentDescription = stringResource(R.string.nav_library),
                  )
                },
                label = { Text(stringResource(R.string.nav_library)) },
                modifier = Modifier.testTag("nav_exams_tab"),
              )

              if (isManagingEnabled) {
                NavigationBarItem(
                  selected = currentRoute == Routes.TEACHER_RESULTS,
                  onClick = {
                    navController.navigate(Routes.TEACHER_RESULTS) {
                      popUpTo(Routes.EXAMS_LIBRARY) { inclusive = false }
                      launchSingleTop = true
                    }
                  },
                  icon = {
                    Icon(
                      if (currentRoute == Routes.TEACHER_RESULTS) Icons.Rounded.Assessment
                      else Icons.Outlined.Assessment,
                      contentDescription = stringResource(R.string.nav_results),
                    )
                  },
                  label = { Text(stringResource(R.string.nav_results)) },
                  modifier = Modifier.testTag("nav_results_tab"),
                )
              } else {
                NavigationBarItem(
                  selected = currentRoute == Routes.HISTORY,
                  onClick = {
                    navController.navigate(Routes.HISTORY) {
                      popUpTo(Routes.EXAMS_LIBRARY) { inclusive = false }
                      launchSingleTop = true
                    }
                  },
                  icon = {
                    Icon(
                      if (currentRoute == Routes.HISTORY) Icons.Rounded.History
                      else Icons.Outlined.History,
                      contentDescription = stringResource(R.string.nav_history),
                    )
                  },
                  label = { Text(stringResource(R.string.nav_history)) },
                  modifier = Modifier.testTag("nav_history_tab"),
                )
              }
            }
          }
        },
        floatingActionButton = {
          if (!useNavigationRail && isManagingEnabled && currentRoute == Routes.EXAMS_LIBRARY) {
            FloatingActionButton(
              onClick = {
                portalViewModel.clearPdfSelection()
                navController.navigate(Routes.UPLOAD_GENERATE)
              },
              containerColor = MaterialTheme.colorScheme.secondary,
              contentColor = MaterialTheme.colorScheme.onSecondary,
              modifier = Modifier.testTag("upload_pdf_fab"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = "Upload PDF and generate exam")
            }
          }
        },
      ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          NavHost(
            navController = navController,
            startDestination = Routes.EXAMS_LIBRARY,
          ) {
            composable(Routes.EXAMS_LIBRARY) {
              ExamsLibraryScreen(
                examsState = examsState,
                submissions = submissionsList,
                isTeacherAccount = isTeacherAccount,
                previewAsStudent = previewAsStudent,
                userProfile = userProfile,
                searchQuery = searchQuery,
                selectedDifficulty = difficultyFilter,
                onTogglePreviewStudent = portalViewModel::togglePreviewAsStudent,
                onEditProfileClick = { showEditProfileDialog = true },
                onSearchQueryChange = portalViewModel::updateSearchQuery,
                onSelectDifficulty = portalViewModel::selectDifficultyFilter,
                onUploadPdfClick = {
                  if (isManagingEnabled) {
                    portalViewModel.clearPdfSelection()
                    navController.navigate(Routes.UPLOAD_GENERATE)
                  }
                },
                onTakeExamClick = { examId ->
                  navController.navigate(Routes.examTaker(examId))
                },
                onInspectQuestionsClick = { examId ->
                  if (isManagingEnabled) {
                    navController.navigate(Routes.examQuestions(examId))
                  }
                },
                onDeleteExam = { exam ->
                  if (isManagingEnabled) {
                    portalViewModel.deleteExam(exam.id)
                  }
                },
              )
            }

            composable(Routes.TEACHER_RESULTS) {
              if (isManagingEnabled) {
                TeacherResultsScreen(
                  submissionsState = submissionsState,
                  exams = examsList,
                  onOpenSubmission = { submissionId ->
                    navController.navigate(Routes.examResult(submissionId))
                  },
                )
              }
            }

            composable(Routes.HISTORY) {
              HistoryScreen(
                submissionsState = submissionsState,
                userProfile = userProfile,
                onEditProfileClick = { showEditProfileDialog = true },
                onOpenSubmission = { submissionId ->
                  navController.navigate(Routes.examResult(submissionId))
                },
              )
            }

            composable(Routes.UPLOAD_GENERATE) {
              if (isTeacherAccount) {
                UploadGenerateScreen(
                  pdfImportState = pdfImportState,
                  generationState = generationState,
                  onPdfPicked = portalViewModel::onPdfSelected,
                  onGenerateExam = { title, count, diff, style, mins ->
                    portalViewModel.generateAndPublishExam(
                      examTitle = title,
                      questionCount = count,
                      difficulty = diff,
                      questionStyle = style,
                      durationMinutes = mins,
                    )
                  },
                  onExamGenerated = { examId ->
                    portalViewModel.resetGenerationState()
                    navController.navigate(Routes.examQuestions(examId)) {
                      popUpTo(Routes.UPLOAD_GENERATE) { inclusive = true }
                    }
                  },
                  onBack = { navController.popBackStack() },
                )
              } else {
                LaunchedEffect(Unit) { navController.popBackStack() }
              }
            }

            composable(
              route = Routes.EXAM_QUESTIONS,
              arguments = listOf(navArgument("examId") { type = NavType.StringType }),
            ) { entry ->
              if (isTeacherAccount) {
                val examId = entry.arguments?.getString("examId").orEmpty()
                val exam by
                  portalViewModel.observeExam(examId).collectAsStateWithLifecycle(initialValue = null)
                val questionsState by
                  portalViewModel
                    .observeQuestions(examId)
                    .collectAsStateWithLifecycle(initialValue = CloudUiState.Loading)

                ExamQuestionsScreen(
                  exam = exam,
                  questionsState = questionsState,
                  onStartExam = { id -> navController.navigate(Routes.examTaker(id)) },
                  onAddQuestion = portalViewModel::addQuestion,
                  onUpdateQuestion = portalViewModel::updateQuestion,
                  onDeleteQuestion = portalViewModel::deleteQuestion,
                  onBack = { navController.popBackStack() },
                )
              } else {
                LaunchedEffect(Unit) { navController.popBackStack() }
              }
            }

            composable(
              route = Routes.EXAM_TAKER,
              arguments = listOf(navArgument("examId") { type = NavType.StringType }),
            ) { entry ->
              val examId = entry.arguments?.getString("examId").orEmpty()
              val sessionViewModel: CloudExamSessionViewModel =
                viewModel(
                  key = "session_${user.uid}_$examId",
                  factory =
                    viewModelFactory {
                      initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        CloudExamSessionViewModel(CloudExamRepository(app))
                      }
                    },
                )
              val effectiveName =
                userProfile?.fullName?.ifBlank { null }
                  ?: user.displayName?.ifBlank { null }
                  ?: if (isTeacherAccount) "Teacher Preview" else "Student"
              val effectiveRoll =
                userProfile?.rollNumber?.ifBlank { null }
                  ?: if (isTeacherAccount) "TEACHER" else "N/A"

              LaunchedEffect(examId, effectiveName, effectiveRoll, isTeacherAccount) {
                sessionViewModel.loadExam(
                  examId = examId,
                  isTeacher = isTeacherAccount,
                  studentName = effectiveName,
                  rollNumber = effectiveRoll,
                )
              }
              val sessionState by sessionViewModel.uiState.collectAsStateWithLifecycle()

              ExamTakerScreen(
                uiState = sessionState,
                onSelectAnswer = sessionViewModel::selectAnswer,
                onClearAnswer = sessionViewModel::clearAnswer,
                onToggleFlag = sessionViewModel::toggleFlag,
                onSelectQuestionIndex = sessionViewModel::goToQuestion,
                onPrevious = sessionViewModel::previousQuestion,
                onNext = sessionViewModel::nextQuestion,
                onSubmitExam = { sessionViewModel.submitExam(autoSubmittedByTimer = false) },
                onRetakeExam = sessionViewModel::retakeExam,
                onExitToLibrary = {
                  navController.popBackStack(Routes.EXAMS_LIBRARY, inclusive = false)
                },
              )
            }

            composable(
              route = Routes.EXAM_RESULT,
              arguments = listOf(navArgument("submissionId") { type = NavType.StringType }),
            ) { entry ->
              val submissionId = entry.arguments?.getString("submissionId").orEmpty()
              val submission by
                portalViewModel
                  .observeSubmission(submissionId)
                  .collectAsStateWithLifecycle(initialValue = null)

              ExamResultScreen(
                submission = submission,
                showStudentIdentity = isManagingEnabled,
                onRetakeExam =
                  if (isManagingEnabled) null
                  else { examId ->
                    navController.navigate(Routes.examTaker(examId)) {
                      popUpTo(Routes.EXAM_RESULT) { inclusive = true }
                    }
                  },
                onBack = { navController.popBackStack() },
              )
            }
          }
        }
      }
    }
  }

  if (showEditProfileDialog) {
    EditStudentProfileDialog(
      initialName = userProfile?.fullName.orEmpty(),
      initialRollNumber = userProfile?.rollNumber.orEmpty(),
      onDismiss = { showEditProfileDialog = false },
      onSave = { name, roll ->
        portalViewModel.saveProfile(fullName = name, rollNumber = roll) {
          showEditProfileDialog = false
        }
      },
    )
  }
}
