package com.hermes.widgetuv.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.hermes.widgetuv.data.LanguageManager
import com.hermes.widgetuv.data.location.LocationProblem
import com.hermes.widgetuv.data.location.PlaceStore
import com.hermes.widgetuv.data.model.Place
import com.hermes.widgetuv.data.repository.UvRepository
import com.hermes.widgetuv.ui.theme.WidgetUVTheme
import com.hermes.widgetuv.worker.UvScheduleManager
import com.hermes.widgetuv.worker.updateAllGlanceWidgets
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UvScheduleManager.setupAllSchedules(applicationContext)

        setContent {
            WidgetUVTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    WidgetUvApp()
                }
            }
        }
    }
}

private enum class Screen { DAY, PLACE, ABOUT }

/** Holds the state of the app and decides which screen is shown; the screens only draw. */
@Composable
private fun WidgetUvApp() {
    val context = LocalContext.current
    val repository = remember { UvRepository(context) }
    val places = remember { PlaceStore(context) }
    val scope = rememberCoroutineScope()

    var screen by rememberSaveable { mutableStateOf(Screen.DAY) }
    var isEnglish by remember { mutableStateOf(LanguageManager.isEnglish(context)) }
    var snapshot by remember { mutableStateOf(repository.snapshot()) }
    var isLoading by remember { mutableStateOf(true) }
    var problem by remember { mutableStateOf<LocationProblem?>(null) }
    var hasFailed by remember { mutableStateOf(false) }
    var lastLoad by remember { mutableStateOf<LocalDateTime?>(null) }
    var loading by remember { mutableStateOf<Job?>(null) }

    fun load() {
        // A new place replaces a download still under way for the previous one.
        loading?.cancel()
        snapshot = repository.snapshot()
        isLoading = true
        loading = scope.launch {
            hasFailed = !repository.sync()
            snapshot = repository.snapshot()
            problem = repository.locationProblem()
            lastLoad = LocalDateTime.now()
            isLoading = false
            updateAllGlanceWidgets(context)
        }
    }

    // Without permission the last known place, or Madrid, is used and the screen says so.
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { load() }

    fun loadAskingForLocation() {
        val needsPermission = places.chosen == null && ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) != PackageManager.PERMISSION_GRANTED
        // Approximate location is enough for a UV forecast: no precise position is requested.
        if (needsPermission) permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) else load()
    }

    LaunchedEffect(Unit) { loadAskingForLocation() }

    // Coming back from recents does not recreate the activity: without this the screen kept showing the
    // hour, and even the day, it was left on.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event != Lifecycle.Event.ON_RESUME || isLoading) return@LifecycleEventObserver
            // Back from the settings with the location allowed or turned on: try again at once.
            val isSolved = problem != null && problem != repository.locationProblem()
            if (isSolved || needsReload(lastLoad, LocalDateTime.now())) load()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = screen != Screen.DAY) { screen = Screen.DAY }

    when (screen) {
        Screen.DAY -> DayScreen(
            snapshot = snapshot,
            isEnglish = isEnglish,
            isLoading = isLoading,
            problem = problem,
            hasFailed = hasFailed,
            onRefresh = { loadAskingForLocation() },
            onSolveLocation = {
                when (problem) {
                    LocationProblem.NO_PERMISSION -> context.openSettings(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)
                    )
                    LocationProblem.TURNED_OFF -> context.openSettings(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                    else -> load()
                }
            },
            onChoosePlace = { screen = Screen.PLACE },
            onAbout = { screen = Screen.ABOUT },
            onToggleLanguage = {
                isEnglish = LanguageManager.toggleLanguage(context)
                scope.launch { updateAllGlanceWidgets(context) }
            }
        )

        Screen.PLACE -> PlaceScreen(
            chosen = places.chosen,
            recent = places.recent,
            isEnglish = isEnglish,
            onBack = { screen = Screen.DAY },
            onChoose = { place: Place? ->
                places.choose(place)
                screen = Screen.DAY
                loadAskingForLocation()
            }
        )

        Screen.ABOUT -> AboutScreen(isEnglish = isEnglish, onBack = { screen = Screen.DAY })
    }
}

private fun Context.openSettings(action: String, data: Uri? = null) {
    runCatching { startActivity(Intent(action, data)) }
}

/** True when the hour on screen is no longer the current one, or the data is more than ten minutes old. */
internal fun needsReload(lastLoad: LocalDateTime?, now: LocalDateTime): Boolean =
    lastLoad != null && (lastLoad.truncatedTo(ChronoUnit.HOURS) != now.truncatedTo(ChronoUnit.HOURS) ||
        Duration.between(lastLoad, now).abs() >= Duration.ofMinutes(10))
