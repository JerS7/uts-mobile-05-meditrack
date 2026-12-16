package com.example.meditrack.ui

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.meditrack.R
import com.example.meditrack.auth.SignedInUser
import com.example.meditrack.model.MedicationRecord
import com.example.meditrack.reminders.nextReminderTime
import com.example.meditrack.ui.state.RecordSummary
import com.example.meditrack.ui.state.SummaryScope
import com.example.meditrack.ui.state.formatTime12h
import com.example.meditrack.ui.state.rememberMedicationFormState
import com.example.meditrack.ui.theme.*
import com.example.meditrack.util.Dates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

private val NavDockShape = RoundedCornerShape(26.dp)

/** Navigation routes. `form` without an ID adds a record; with an ID it edits that record. */
object Routes {
    const val HOME = "home"
    const val HISTORY = "riwayat"
    const val FORM = "form?id={id}"
    const val DETAIL = "detail/{id}"
    const val REMINDERS = "pengingat"
    const val ARG_ID = "id"

    fun form(id: String? = null) = if (id == null) "form" else "form?id=${Uri.encode(id)}"
    fun detail(id: String) = "detail/${Uri.encode(id)}"
}

/** The four items in the bottom navigation bar; [route] is the pattern that marks the item active. */
enum class TopLevel(val route: String, val target: String, @param:StringRes val label: Int, val icon: ImageVector) {
    HOME(Routes.HOME, Routes.HOME, R.string.nav_home, MediTrackIcons.Home),
    LOG(Routes.FORM, Routes.form(), R.string.nav_log, MediTrackIcons.Add),
    REMINDERS(Routes.REMINDERS, Routes.REMINDERS, R.string.nav_reminders, MediTrackIcons.Bell),
    HISTORY(Routes.HISTORY, Routes.HISTORY, R.string.nav_history, MediTrackIcons.History),
}

/** A dose to log, opened from a reminder notification. */
data class DosePrefill(val medicine: String, val scheduledTime: String)

/** Opens a bottom-bar page: one copy each, and each page keeps its own back stack and state. */
private fun NavHostController.navigateTopLevel(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun MediTrackApp(
    model: MedicationViewModel = viewModel(),
    prefill: DosePrefill? = null,
    onPrefillHandled: () -> Unit = {},
    user: SignedInUser? = null,
    onSignOut: () -> Unit = {},
) {
    val resources = LocalResources.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val records by model.records.collectAsStateWithLifecycle()
    val reminders by model.reminders.collectAsStateWithLifecycle()
    var summaryScope by rememberSaveable { mutableStateOf(SummaryScope.TODAY) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // The dashboard shows the next enabled reminder; refresh the countdown every minute.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000 - now % 60_000)
            now = System.currentTimeMillis()
        }
    }
    val nextReminder = reminders.filter { it.enabled }
        .map { it to nextReminderTime(it.hour, it.minute, now, repeat = it.repeat, daysMask = it.daysMask) }
        .minByOrNull { it.second }
        ?.let { (reminder, time) ->
            NextReminder(reminder.medicine, formatTime12h(reminder.hour, reminder.minute), (time - now + 59_999) / 60_000)
        }
    fun notify(message: String, action: String? = null, onAction: suspend () -> Unit = {}) {
        scope.launch {
            if (snackbar.showSnackbar(message, action, withDismissAction = action == null) == SnackbarResult.ActionPerformed) {
                try { onAction() }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { snackbar.showSnackbar(resources.getString(R.string.action_failed)) }
            }
        }
    }

    /** Deletes [record] and offers Urungkan, which saves the same record (same ID) again. */
    fun deleteWithUndo(record: MedicationRecord) {
        scope.launch {
            try {
                model.delete(record.id)
                notify(resources.getString(R.string.record_deleted, record.name), resources.getString(R.string.action_undo)) {
                    model.save(record)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                notify(resources.getString(R.string.action_failed))
            }
        }
    }

    // A tap on a reminder notification opens the form; the form itself fills in the dose.
    LaunchedEffect(prefill) {
        if (prefill != null) navController.navigateTopLevel(Routes.form())
    }

    Scaffold(
        // A faint mint wash behind every page; the pages themselves stay transparent.
        modifier = Modifier.background(PageGradient),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Box(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                NavigationBar(
                    containerColor = CardSurface,
                    tonalElevation = 0.dp,
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .shadow(
                            elevation = 14.dp,
                            shape = NavDockShape,
                            ambientColor = TextPrimary.copy(alpha = 0.08f),
                            spotColor = TextPrimary.copy(alpha = 0.14f),
                        )
                        .clip(NavDockShape)
                        .border(1.dp, TrackBackground.copy(alpha = 0.85f), NavDockShape),
                ) {
                    // Detail has no tab of its own, so the tab it was opened from stays lit.
                    val current = backStackEntry?.destination
                    val destination = if (current?.route == Routes.DETAIL) navController.previousBackStackEntry?.destination else current
                    TopLevel.entries.forEach { item ->
                        NavigationBarItem(
                            selected = destination?.hierarchy?.any { it.route == item.route } == true,
                            onClick = { navController.navigateTopLevel(item.target) },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(stringResource(item.label)) },
                            modifier = Modifier.testTag("nav-${item.name.lowercase()}"),
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = TealInk,
                                selectedTextColor = TealInk,
                                indicatorColor = TealContainer,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding).imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            val content = Modifier.widthIn(max = 600.dp).fillMaxSize()
            NavHost(
                navController, startDestination = Routes.HOME, modifier = Modifier.fillMaxSize(),
                // Pages fade in and rise slightly instead of the default slow cross-fade.
                enterTransition = { fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 30 } },
                exitTransition = { fadeOut(tween(160)) },
                popEnterTransition = { fadeIn(tween(260)) },
                popExitTransition = { fadeOut(tween(160)) + slideOutVertically(tween(200)) { it / 30 } },
            ) {
                composable(Routes.HOME) {
                    // "Hari ini" follows the clock above, so the counts switch to the new day at midnight.
                    val today = Dates.today(now)
                    val summaryDate = if (summaryScope == SummaryScope.TODAY) today else null
                    val summary by remember(summaryDate) { model.summary(summaryDate) }
                        .collectAsStateWithLifecycle(null)
                    RecordsContent(records, content, onRetry = model::retry) { loaded ->
                        HomeScreen(
                            records = loaded, modifier = content,
                            onLogDose = { navController.navigateTopLevel(Routes.form()) },
                            onOpenHistory = { navController.navigateTopLevel(Routes.HISTORY) },
                            onOpenReminders = { navController.navigateTopLevel(Routes.REMINDERS) },
                            nextReminder = nextReminder,
                            hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY),
                            onOpenRecord = { record -> navController.navigate(Routes.detail(record.id)) },
                            today = today,
                            summaryScope = summaryScope,
                            summary = summary ?: RecordSummary(0, 0, 0),
                            onSummaryScopeChange = { summaryScope = it },
                            user = user,
                            onSignOut = onSignOut,
                            onAddDemoRecords = {
                                scope.launch {
                                    try {
                                        model.addDemoRecords()
                                        notify(resources.getString(R.string.demo_added))
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        notify(resources.getString(R.string.action_failed))
                                    }
                                }
                            },
                        )
                    }
                }
                composable(Routes.HISTORY) {
                    val history by model.history.collectAsStateWithLifecycle()
                    // Empty-state choice: no records at all, or none that match the filters.
                    val databaseEmpty = (records as? RecordsState.Loaded)?.records?.isEmpty() == true
                    RecordsContent(history, content, onRetry = model::retry) { loaded ->
                        HistoryScreen(
                            records = loaded, modifier = content,
                            filter = model.historyFilter, databaseEmpty = databaseEmpty,
                            onFilterChange = model::updateHistoryFilter,
                            onOpen = { record -> navController.navigate(Routes.detail(record.id)) },
                        )
                    }
                }
                composable(
                    Routes.DETAIL,
                    arguments = listOf(navArgument(Routes.ARG_ID) { type = NavType.StringType }),
                ) { entry ->
                    val id = entry.arguments?.getString(Routes.ARG_ID).orEmpty()
                    // Observed by ID: after Ubah > Simpan Perubahan this page shows the new values.
                    val detail by remember(id) { model.recordDetail(id) }
                        .collectAsStateWithLifecycle(RecordDetailState.Loading)
                    when (val state = detail) {
                        RecordDetailState.Loading -> Box(content, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        RecordDetailState.NotFound -> NotFound(content, onBack = { navController.popBackStack() })
                        is RecordDetailState.Found -> DetailScreen(
                            record = state.record, modifier = content,
                            onBack = { navController.popBackStack() },
                            onEdit = { navController.navigate(Routes.form(state.record.id)) },
                            onDelete = {
                                // Leave first, so this page never flashes "not found" for the deleted record.
                                navController.popBackStack()
                                deleteWithUndo(state.record)
                            },
                        )
                    }
                }
                composable(
                    Routes.FORM,
                    arguments = listOf(navArgument(Routes.ARG_ID) { type = NavType.StringType; nullable = true; defaultValue = null }),
                ) { entry ->
                    val id = entry.arguments?.getString(Routes.ARG_ID)
                    // Each form entry keeps its own draft, so a new-record draft survives switching pages.
                    val form = rememberMedicationFormState()
                    var notFound by remember(id) { mutableStateOf(false) }
                    LaunchedEffect(id) {
                        if (id == null) {
                            if (form.isEditing) form.reset()
                        } else if (form.editingId != id) {
                            try {
                                val record = model.find(id)
                                if (record != null) form.load(record) else notFound = true
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                notFound = true
                            }
                        }
                    }
                    LaunchedEffect(id, prefill) {
                        if (id == null && prefill != null) {
                            val clock = Calendar.getInstance()
                            form.prefillFromReminder(
                                prefill.medicine, prefill.scheduledTime,
                                formatTime12h(clock.get(Calendar.HOUR_OF_DAY), clock.get(Calendar.MINUTE)),
                            )
                            onPrefillHandled()
                        }
                    }
                    when {
                        notFound -> NotFound(content, onBack = { navController.popBackStack() })
                        id != null && form.editingId != id -> Box(content, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        else -> LogScreen(
                            form = form, modifier = content,
                            onSave = model::save,
                            onSaved = { record, wasEditing ->
                                if (wasEditing) {
                                    navController.popBackStack()
                                    notify(resources.getString(R.string.changes_saved, record.name))
                                } else {
                                    notify(resources.getString(R.string.record_saved, record.name))
                                }
                            },
                            onCancelEdit = { navController.popBackStack() },
                            searchMedicines = model::searchMedicines,
                        )
                    }
                }
                composable(Routes.REMINDERS) {
                    ReminderScreen(modifier = content, searchMedicines = model::searchMedicines)
                }
            }
        }
    }
}

/** Shows a spinner while loading, an error with retry on failure, and [loaded] otherwise. */
@Composable
private fun RecordsContent(
    state: RecordsState,
    modifier: Modifier,
    onRetry: () -> Unit,
    loaded: @Composable (List<MedicationRecord>) -> Unit,
) {
    when (state) {
        RecordsState.Loading -> Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        RecordsState.Failed -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(stringResource(R.string.load_failed))
            TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
        }
        is RecordsState.Loaded -> loaded(state.records)
    }
}
