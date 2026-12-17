package com.example.skupsie.ui

import androidx.activity.compose.BackHandler
import kotlinx.coroutines.launch
import com.example.skupsie.BuildConfig
import com.example.skupsie.data.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.skupsie.ui.quote.QuoteUiState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.skupsie.ui.components.*
import com.example.skupsie.ui.theme.SkupSieTheme

import androidx.compose.foundation.layout.WindowInsets
import com.example.skupsie.ui.auth.*
import com.example.skupsie.ui.tasks.*
import com.example.skupsie.ui.session.*
import com.example.skupsie.ui.history.*
import com.example.skupsie.ui.statistics.*
import com.example.skupsie.ui.settings.*

enum class DemoScreen(val title: String) {
    HOME("Nowa sesja"), LOGIN("Logowanie"), REGISTER("Rejestracja"),
    TASKS("Zadania"), ADD_TASK("Dodawanie zadania"), EDIT_TASK("Edycja zadania"),
    TASK_DETAILS("Szczegóły zadania"), FOCUS("Sesja skupienia"),
    MOVEMENT("Telefon podniesiony"), SUMMARY("Podsumowanie"), BREAK("Przerwa"),
    HISTORY("Historia"), SESSION_DETAILS("Szczegóły sesji"),
    STATISTICS("Statystyki i kalendarz"), SETTINGS("Ustawienia")
}

/** Osobna powłoka prezentacyjna. Nie przechowuje danych aplikacji. */
@Composable
fun UiShowcase(
    darkTheme: Boolean = true,
    onDarkThemeChange: (Boolean) -> Unit = {},
    quoteState: QuoteUiState = QuoteUiState(),
    onOpenFocus: () -> Unit = {}, onOtherQuote: () -> Unit = {}, onRetryQuote: () -> Unit = {},
    repository: LocalRepository? = null,
    sessions: com.example.skupsie.session.SessionController? = null,
    settings: AppSettings = AppSettings(),
    onSaveSettings: (AppSettings) -> Unit = {},
    settingsOperation: OperationState = OperationState(),
    onLogout: () -> Unit = {},
    onDeleteTask: (String) -> Unit = {},
    onImportDemo: () -> Unit = {},
    operation: OperationState = OperationState(),
    dataStatus: @Composable () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var logoutError by remember { mutableStateOf<String?>(null) }
    val data = LocalAccountData.current
    var selectedTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSessionId by rememberSaveable { mutableStateOf<String?>(null) }
    var stack by rememberSaveable { mutableStateOf(arrayListOf(DemoScreen.HOME.name)) }
    var visit by rememberSaveable { mutableStateOf(java.util.UUID.randomUUID().toString()) }
    var draftTask by rememberSaveable { mutableStateOf<String?>(null) }
    var studyMinutes by rememberSaveable(settings.studyMinutes) { mutableIntStateOf(settings.studyMinutes) }
    var breakMinutes by rememberSaveable(settings.breakMinutes) { mutableIntStateOf(settings.breakMinutes) }
    var strict by rememberSaveable(settings.strict) { mutableStateOf(settings.strict) }
    val draft = SessionDraft(draftTask?.takeIf { id -> data.tasks.any { it.id == id } }, studyMinutes, breakMinutes, strict)
    fun updateDraft(value: SessionDraft) {
        draftTask = value.taskId; studyMinutes = value.studyMinutes; breakMinutes = value.breakMinutes; strict = value.strict
    }
    LaunchedEffect(data.tasks) { if (draftTask != null && data.tasks.none { it.id == draftTask }) draftTask = null }
    var showMenu by remember { mutableStateOf(false) }
    var sessionReady by remember(sessions) { mutableStateOf(false) }
    val screen = DemoScreen.valueOf(stack.last())
    fun navigate(destination: DemoScreen) {
        if (destination != screen) {
            val active = sessions?.state?.value
            visit = if (destination == DemoScreen.FOCUS && active?.row?.userId == repository?.uid && active?.finished == false)
                active.requestKey else java.util.UUID.randomUUID().toString()
            stack = ArrayList(stack + destination.name)
        }
    }
    LaunchedEffect(sessions) {
        try {
            sessions?.recover()
            val running = sessions?.state?.value
            if (running?.row?.userId == repository?.uid && running?.row != null) {
                if (!running.finished) {
                    visit = running.requestKey
                    stack = arrayListOf(DemoScreen.FOCUS.name)
                } else if (running.requestKey.isEmpty()) {
                    selectedSessionId = running.row.id
                    stack = arrayListOf(DemoScreen.SUMMARY.name)
                }
            }
            sessionReady = true
        } catch (_: Exception) { logoutError = "Nie udało się odczytać stanu sesji. Uruchom aplikację ponownie." }
    }
    fun back() {
        if (stack.size > 1) stack = ArrayList(stack.dropLast(1))
    }
    fun tab(index: Int) {
        stack = arrayListOf(listOf(DemoScreen.HOME, DemoScreen.TASKS, DemoScreen.HISTORY, DemoScreen.STATISTICS)[index].name)
    }
    BackHandler(showMenu || stack.size > 1) {
        if (showMenu) showMenu = false else back()
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            // Narzędzia prezentacji poza docelowym interfejsem aplikacji.
            Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { back() }, enabled = stack.size > 1) { Text("Wstecz") }
                    Text("SkupSię", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall)
                }
            }
            dataStatus()
            logoutError?.let { Text(it) }
            Box(Modifier.weight(1f)) {
                run {
                    val hideBottom = screen in listOf(DemoScreen.HOME, DemoScreen.LOGIN, DemoScreen.REGISTER,
                        DemoScreen.FOCUS, DemoScreen.MOVEMENT, DemoScreen.BREAK)
                    Scaffold(
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        bottomBar = {
                            if (!hideBottom) {
                                val selected = when (screen) {
                                    DemoScreen.TASKS, DemoScreen.ADD_TASK, DemoScreen.EDIT_TASK, DemoScreen.TASK_DETAILS -> 1
                                    DemoScreen.HISTORY, DemoScreen.SESSION_DETAILS -> 2
                                    DemoScreen.STATISTICS -> 3
                                    else -> 0
                                }
                                NavigationBar(containerColor = MaterialTheme.colorScheme.background,
                                    windowInsets = WindowInsets(0, 0, 0, 0)) {
                                    listOf("Sesja", "Zadania", "Historia", "Statystyki").forEachIndexed { index, label ->
                                        NavigationBarItem(selected == index, { tab(index) },
                                            icon = { NavigationIcon(index) }, label = { Text(label, maxLines = 1) })
                                    }
                                }
                            }
                        }
                    ) { padding ->
                        Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
                            CompositionLocalProvider(LocalSelectedTask provides selectedTaskId,
                                LocalSelectedSession provides selectedSessionId, LocalSessionDraft provides draft) {
                            key(screen) {
                                when (screen) {
                                    DemoScreen.HOME -> NewSessionScreen(draft = draft, onDraftChange = ::updateDraft,
                                        streak = calculateStatistics(data.sessions).current, onStart = { navigate(DemoScreen.FOCUS) }, onTab = ::tab,
                                        onSettings = { navigate(DemoScreen.SETTINGS) })
                                    DemoScreen.LOGIN -> Text("Logowanie jest dostępne po wylogowaniu.")
                                    DemoScreen.REGISTER -> Text("Rejestracja jest dostępna po wylogowaniu.")
                                    DemoScreen.TASKS -> TasksScreen({ navigate(DemoScreen.ADD_TASK) },
                                        { id -> selectedTaskId = id; navigate(DemoScreen.EDIT_TASK) },
                                        { id -> selectedTaskId = id; navigate(DemoScreen.TASK_DETAILS) },
                                        onDelete = onDeleteTask, operation = operation)
                                    DemoScreen.ADD_TASK, DemoScreen.EDIT_TASK -> {
                                        if (repository != null) {
                                            val editor: TaskEditorViewModel = viewModel(key = "task:$visit",
                                                factory = viewModelFactory { initializer { TaskEditorViewModel(repository) } })
                                            val editing by editor.state.collectAsStateWithLifecycle()
                                            TaskFormScreen(editing = screen == DemoScreen.EDIT_TASK,
                                                operation = editing, defaultMinutes = settings.studyMinutes,
                                                onSave = { editor.save(if (screen == DemoScreen.EDIT_TASK) selectedTaskId else null, it) },
                                                onClose = { tab(1) })
                                        } else TaskFormScreen()
                                    }
                                    DemoScreen.TASK_DETAILS -> TaskDetailsScreen({
                                        data.task(selectedTaskId)?.let { updateDraft(draft.copy(taskId = it.id, studyMinutes = it.defaultMinutes)) }
                                        navigate(DemoScreen.FOCUS)
                                    },
                                        { navigate(DemoScreen.EDIT_TASK) }, { id -> selectedSessionId = id; navigate(DemoScreen.SESSION_DETAILS) })
                                    DemoScreen.FOCUS -> {
                                        LaunchedEffect(Unit) { onOpenFocus() }
                                        if (repository != null && sessions != null && sessionReady) LocalTimer(sessions, repository.uid, draft.taskId, draft.studyMinutes,
                                            draft.strict, settings.sound, visit, quoteState, onOtherQuote, onRetryQuote) { id ->
                                            selectedSessionId = id; stack = arrayListOf(DemoScreen.SUMMARY.name)
                                        }
                                    }
                                    DemoScreen.MOVEMENT -> Text("Otwórz aktywną sesję, aby zobaczyć stan monitorowania.")
                                    DemoScreen.SUMMARY -> SummaryScreen({ navigate(DemoScreen.BREAK) }, { navigate(DemoScreen.HOME) })
                                    DemoScreen.BREAK -> BreakScreen { navigate(DemoScreen.HOME) }
                                    DemoScreen.HISTORY -> HistoryScreen { id -> selectedSessionId = id; navigate(DemoScreen.SESSION_DETAILS) }
                                    DemoScreen.SESSION_DETAILS -> {
                                        if (repository != null) {
                                            val editor: SessionEditorViewModel = viewModel(key = "session:$visit",
                                                factory = viewModelFactory { initializer { SessionEditorViewModel(repository) } })
                                            val edit by editor.state.collectAsStateWithLifecycle()
                                            SessionDetailsScreen(operation = edit,
                                                onNote = { note -> selectedSessionId?.let { editor.saveNote(it, note) } },
                                                onDelete = { selectedSessionId?.let(editor::delete) }, onClose = { tab(2) })
                                        } else SessionDetailsScreen()
                                    }
                                    DemoScreen.STATISTICS -> StatisticsScreen()
                                    DemoScreen.SETTINGS -> SettingsScreen(darkTheme = darkTheme,
                                        onDarkThemeChange = onDarkThemeChange,
                                        onLogout = { scope.launch {
                                            try {
                                                sessions?.stop("Wylogowanie")
                                                if (sessions?.state?.value?.saving == true) error("Zapis trwa")
                                                onLogout()
                                            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                                            catch (_: Exception) { logoutError = "Nie udało się zakończyć sesji przed wylogowaniem." }
                                        } }, settings = settings, onSave = onSaveSettings, operation = settingsOperation)
                                }
                            }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 320, heightDp = 740)
@Composable
private fun ShowcasePreview() { SkupSieTheme { UiShowcase() } }
