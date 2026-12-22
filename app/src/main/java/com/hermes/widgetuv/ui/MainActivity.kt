package com.hermes.widgetuv.ui

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.isSystemInDarkTheme
import com.hermes.widgetuv.data.model.formatUv
import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.hermes.widgetuv.data.model.LocationSource
import com.hermes.widgetuv.BuildConfig
import com.hermes.widgetuv.R
import com.hermes.widgetuv.data.LanguageManager
import com.hermes.widgetuv.data.model.UvCurrentInfo
import com.hermes.widgetuv.data.model.UvHourlyPoint
import com.hermes.widgetuv.data.model.UvRiskLevel
import com.hermes.widgetuv.data.repository.UvRepository
import com.hermes.widgetuv.ui.theme.WidgetUVTheme
import com.hermes.widgetuv.worker.UvScheduleManager
import com.hermes.widgetuv.worker.updateAllGlanceWidgets
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale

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
                    UvMainScreen()
                }
            }
        }
    }
}

data class RecommendationCardData(
    val icon: String,
    val title: String,
    val description: String,
    val detailBadge: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UvMainScreen() {
    val context = LocalContext.current
    val repository = remember { UvRepository(context) }
    val scope = rememberCoroutineScope()
    val hourlyListState = rememberLazyListState()

    var isEnglish by remember { mutableStateOf(LanguageManager.isEnglish(context)) }
    var uvInfo by remember { mutableStateOf<UvCurrentInfo?>(null) }
    var hourlyList by remember { mutableStateOf<List<UvHourlyPoint>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var lastLoad by remember { mutableStateOf<LocalDateTime?>(null) }
    var selectedRecTab by remember { mutableIntStateOf(0) }

    fun loadData(forceGps: Boolean = true) {
        scope.launch {
            isLoading = true
            val (info, hourly) = repository.getCurrentUvInfo(forceGpsSync = forceGps, slotTag = "APP_OPEN")
            uvInfo = info
            hourlyList = hourly
            lastLoad = LocalDateTime.now()
            isLoading = false
            updateAllGlanceWidgets(context)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            loadData(forceGps = true)
        } else {
            val msg = if (isEnglish) "Permission denied. Using saved location." else "Permiso no concedido. Usando provincia guardada."
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            loadData(forceGps = false)
        }
    }

    // Auto-update GPS & Province on App Launch
    LaunchedEffect(Unit) {
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasCoarse) {
            permissionLauncher.launch(
                // Approximate location is enough for a UV forecast: no GPS-precise position is requested.
                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        } else {
            loadData(forceGps = true)
        }
    }

    // Coming back from recents does not recreate the activity: without this the screen kept showing the
    // hour, and even the day, it was left on.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !isLoading && needsReload(lastLoad, LocalDateTime.now())) {
                val (info, hourly) = repository.cachedUvInfo()
                uvInfo = info.takeIf { it.hasData }
                hourlyList = hourly
                loadData(forceGps = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Center hourly curve on current hour automatically
    LaunchedEffect(hourlyList, lastLoad) {
        if (hourlyList.isNotEmpty()) {
            val currentHour = LocalDateTime.now().hour
            val currentHourIndex = hourlyList.indexOfFirst {
                it.hourLabel.startsWith(String.format(Locale.US, "%02d", currentHour))
            }
            if (currentHourIndex >= 0) {
                val targetScrollIndex = (currentHourIndex - 2).coerceAtLeast(0)
                hourlyListState.animateScrollToItem(targetScrollIndex)
            }
        }
    }

    val isWide = LocalConfiguration.current.screenWidthDp >= 600

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isEnglish) "UV Index" else "Índice UV",
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    // Flag Toggle Button for Language Switch (ES <-> EN)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .semantics(mergeDescendants = true) {
                                contentDescription = if (isEnglish) "Language: English. Switch to Spanish" else "Idioma: español. Cambiar a inglés"
                                role = Role.Button
                            }
                            .clickable {
                                isEnglish = LanguageManager.toggleLanguage(context)
                                scope.launch {
                                    updateAllGlanceWidgets(context)
                                }
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (isEnglish) "🇬🇧 EN" else "🇪🇸 ES",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isLoading && uvInfo == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (uvInfo?.hasData == false) {
                NoDataNotice(isEnglish = isEnglish, isLoading = isLoading, onRetry = { loadData(forceGps = true) })
            } else {
                uvInfo?.let { info ->
                    val risk = info.riskLevel
                    val riskColor = Color(android.graphics.Color.parseColor(risk.hexColor))
                    val currentHour = LocalDateTime.now().hour

                    // Wide screens (inner screen of a foldable, tablets): current index on the left,
                    // forecast and advice on the right. On phones both groups stack as before.
                    AdaptivePanes(
                        isWide = isWide,
                        first = {
                            // 1. Clickable Province Location Badge
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                                modifier = Modifier
                                    .padding(bottom = 8.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClickLabel = if (isEnglish) "Update location" else "Actualizar ubicación") { loadData(forceGps = true) }
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = if (isEnglish) "Location: ${info.locationName}" else "Ubicación: ${info.locationName}"
                                        role = Role.Button
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "📍 ${info.locationName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isLoading) "⏳" else "🔄",
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            if (!isLoading && info.locationSource != LocationSource.CURRENT) {
                                LocationNotice(isEnglish = isEnglish, info = info)
                            }

                            // 2. UV Circle Display
                            val onDark = isSystemInDarkTheme()
                            Box(
                                modifier = Modifier
                                    .sizeIn(minWidth = 160.dp, minHeight = 160.dp)
                                    // Background only: clipping to the circle cut the level badge with large text.
                                    .background(riskColor.copy(alpha = 0.15f), CircleShape)
                                    .padding(16.dp)
                                    .clearAndSetSemantics {
                                        contentDescription = risk.spokenDescription(formatUv(info.currentUv, isEnglish), isEnglish)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = formatUv(info.currentUv, isEnglish),
                                        fontSize = 48.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = risk.textColor(onDark)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = riskColor
                                    ) {
                                        Text(
                                            text = risk.getLabel(isEnglish).uppercase(Locale.getDefault()),
                                            color = risk.badgeTextColor,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // 3. Peak Info Card (Value under "Peak UV today:")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = if (isEnglish) "☀️ Peak UV today:" else "☀️ Pico máximo hoy:",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        val peakText = if (isEnglish) {
                                            "${formatUv(info.maxTodayUv, isEnglish)} UV at ${info.maxTime}"
                                        } else {
                                            "${formatUv(info.maxTodayUv, isEnglish)} UV a las ${info.maxTime}"
                                        }
                                        Text(
                                            text = peakText,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                        },
                        second = {
                            // 4. Hourly Curve
                            if (hourlyList.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isEnglish) "Hourly Forecast" else "Curva Horaria",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isEnglish) "7:00 to 22:00" else "7:00 a 22:00",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.outline,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                LazyRow(
                                    state = hourlyListState,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    itemsIndexed(hourlyList) { _, item ->
                                        val itemRisk = UvRiskLevel.fromValue(item.uv)
                                        val itemColor = Color(android.graphics.Color.parseColor(itemRisk.hexColor))
                                        val isThisHour = item.hourLabel.startsWith(String.format(Locale.US, "%02d", currentHour))

                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .clearAndSetSemantics {
                                                    val now = if (isThisHour) (if (isEnglish) ", now" else ", ahora") else ""
                                                    contentDescription = "${item.hourLabel}$now: " +
                                                        itemRisk.spokenDescription(formatUv(item.uv, isEnglish), isEnglish)
                                                }
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (isThisHour) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                                    else MaterialTheme.colorScheme.surface
                                                )
                                                .then(
                                                    if (isThisHour) Modifier.border(
                                                        width = 1.5.dp,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        shape = RoundedCornerShape(10.dp)
                                                    )
                                                    else Modifier
                                                )
                                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = item.hourLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isThisHour) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isThisHour) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(3.dp))
                                            if (isThisHour) {
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = MaterialTheme.colorScheme.primary
                                                ) {
                                                    Text(
                                                        text = if (isEnglish) "NOW" else "AHORA",
                                                        color = MaterialTheme.colorScheme.onPrimary,
                                                        fontSize = 8.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                                                    )
                                                }
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(itemColor)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = formatUv(item.uv, isEnglish),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = itemRisk.textColor(isSystemInDarkTheme())
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // 5. Interactive Recommendation Carousel (Fully Bilingual)
                            val recCards = remember(info.currentUv, isEnglish) {
                                if (isEnglish) {
                                    listOf(
                                        RecommendationCardData(
                                            icon = "🛡️",
                                            title = "Personalized Sun Protection",
                                            description = risk.adviceEn,
                                            detailBadge = when (risk) {
                                                UvRiskLevel.LOW -> "Minimal Risk"
                                                UvRiskLevel.MODERATE -> "Moderate Protection"
                                                UvRiskLevel.HIGH -> "High Protection"
                                                UvRiskLevel.VERY_HIGH -> "Very High Protection"
                                                UvRiskLevel.EXTREME -> "Maximum Alert"
                                            }
                                        ),
                                        RecommendationCardData(
                                            icon = "🧴",
                                            title = "Sun Protection Factor (SPF)",
                                            description = when (risk) {
                                                UvRiskLevel.LOW -> "SPF 15+ recommended for fair skin during prolonged exposure."
                                                UvRiskLevel.MODERATE -> "Apply SPF 30 or 50 every 2 hours or after swimming."
                                                UvRiskLevel.HIGH -> "SPF 50+ essential, along with a wide-brimmed hat and sunglasses."
                                                UvRiskLevel.VERY_HIGH, UvRiskLevel.EXTREME -> "Broad-spectrum SPF 50+ (UVA/UVB) and UV-protective shirt required."
                                            },
                                            detailBadge = when (risk) {
                                                UvRiskLevel.LOW -> "SPF 15+"
                                                UvRiskLevel.MODERATE -> "SPF 30"
                                                else -> "SPF 50+"
                                            }
                                        ),
                                        RecommendationCardData(
                                            icon = "☀️",
                                            title = "Vitamin D Synthesis",
                                            description = when {
                                                info.currentUv < 1.0 -> "Low UV: 30-40+ minutes of outdoor exposure needed for daily Vitamin D synthesis."
                                                info.currentUv < 6.0 -> "Optimal UV: 10 to 15 minutes of sun on face and arms provides the full daily dose."
                                                else -> "Caution: Daily synthesis achieved in under 8 minutes. Avoid direct prolonged exposure to prevent cellular damage."
                                            },
                                            detailBadge = "Bone & Immune Health"
                                        ),
                                        RecommendationCardData(
                                            icon = "👁️",
                                            title = "Eye Care & Sensitive Skin",
                                            description = "UV radiation accelerates photoaging and cataracts. Always wear certified UV400 sunglasses and protect young children.",
                                            detailBadge = "UV400 Filter"
                                        )
                                    )
                                } else {
                                    listOf(
                                        RecommendationCardData(
                                            icon = "🛡️",
                                            title = "Fotoprotección Personalizada",
                                            description = risk.adviceEs,
                                            detailBadge = when (risk) {
                                                UvRiskLevel.LOW -> "Riesgo Mínimo"
                                                UvRiskLevel.MODERATE -> "Protección Moderada"
                                                UvRiskLevel.HIGH -> "Protección Alta"
                                                UvRiskLevel.VERY_HIGH -> "Protección Muy Alta"
                                                UvRiskLevel.EXTREME -> "Alerta Máxima"
                                            }
                                        ),
                                        RecommendationCardData(
                                            icon = "🧴",
                                            title = "Factor Solar (FPS)",
                                            description = when (risk) {
                                                UvRiskLevel.LOW -> "FPS 15+ recomendado en pieles claras si la exposición es prolongada."
                                                UvRiskLevel.MODERATE -> "Usa FPS 30 o 50 y reaplica cada 2 horas o tras bañarte."
                                                UvRiskLevel.HIGH -> "Indispensable FPS 50+, sombrero de ala ancha y gafas de sol."
                                                UvRiskLevel.VERY_HIGH, UvRiskLevel.EXTREME -> "FPS 50+ de amplio espectro (UVA/UVB) y camiseta con protección UV."
                                            },
                                            detailBadge = when (risk) {
                                                UvRiskLevel.LOW -> "FPS 15+"
                                                UvRiskLevel.MODERATE -> "FPS 30"
                                                else -> "FPS 50+"
                                            }
                                        ),
                                        RecommendationCardData(
                                            icon = "☀️",
                                            title = "Síntesis de Vitamina D",
                                            description = when {
                                                info.currentUv < 1.0 -> "Radiación baja: se requieren más de 30-40 min al aire libre para síntesis de Vitamina D."
                                                info.currentUv < 6.0 -> "Nivel óptimo: 10 a 15 minutos de sol en brazos y rostro bastan para la dosis diaria."
                                                else -> "Atención: La síntesis se logra en menos de 8 min. Evita el sol directo para no dañar el ADN celular."
                                            },
                                            detailBadge = "Salud Ósea e Inmune"
                                        ),
                                        RecommendationCardData(
                                            icon = "👁️",
                                            title = "Ojos y Piel Sensible",
                                            description = "La radiación UV acelera el fotoenvejecimiento y cataratas. Usa gafas homologadas con filtro UV400 y extrema cuidado en niños.",
                                            detailBadge = "Filtro UV400"
                                        )
                                    )
                                }
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isEnglish) "Health Recommendations" else "Recomendaciones de Salud",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(start = 8.dp).clearAndSetSemantics {
                                                contentDescription = if (isEnglish) "Tip ${selectedRecTab + 1} of ${recCards.size}"
                                                    else "Consejo ${selectedRecTab + 1} de ${recCards.size}"
                                            }
                                        ) {
                                            recCards.indices.forEach { index ->
                                                val isSelected = selectedRecTab == index
                                                Box(
                                                    modifier = Modifier
                                                        .size(if (isSelected) 8.dp else 5.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isSelected) MaterialTheme.colorScheme.primary
                                                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
                                                        )
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    val currentCard = recCards[selectedRecTab]
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(text = currentCard.icon, fontSize = 20.sp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = currentCard.title,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = currentCard.detailBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = currentCard.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = {
                                                selectedRecTab = if (selectedRecTab > 0) selectedRecTab - 1 else recCards.size - 1
                                            },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                        ) {
                                            Text(
                                                text = if (isEnglish) "◀ Previous" else "◀ Anterior",
                                                fontSize = 12.sp
                                            )
                                        }
                                        Text(
                                            text = "${selectedRecTab + 1} / ${recCards.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                        TextButton(
                                            onClick = {
                                                selectedRecTab = (selectedRecTab + 1) % recCards.size
                                            },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                        ) {
                                            Text(
                                                text = if (isEnglish) "Next ▶" else "Siguiente ▶",
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // 6. Action Button
                            Button(
                                onClick = { loadData(forceGps = true) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.5.dp
                                    )
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Text("📍", fontSize = 16.sp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isEnglish) "Update location & UV" else "Actualizar ubicación y UV",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Subtle GPS schedule hint
                            val dateStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(info.lastUpdated))
                            val syncText = if (isEnglish) {
                                "Updated: $dateStr · Automatic at 7:00 AM and 2:00 PM\nThe place is updated when you open the app"
                            } else {
                                "Actualizado: $dateStr · Automático a las 7:00 y 14:00\nEl lugar se actualiza al abrir la app"
                            }
                            Text(
                                text = syncText,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            // 7. Mosqueteroweb Authorship Footer
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_mosqueteroweb),
                                    contentDescription = "Mosqueteroweb",
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = if (isEnglish) {
                                        "Widget UV v${BuildConfig.VERSION_NAME} • By Mosqueteroweb • Open Source (GPLv3)"
                                    } else {
                                        "Widget UV v${BuildConfig.VERSION_NAME} • Por Mosqueteroweb • Código Libre (GPLv3)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                    textAlign = TextAlign.Start
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    )
                }
            }
        }
    }
}

/** True when the hour on screen is no longer the current one, or the data is more than ten minutes old. */
internal fun needsReload(lastLoad: LocalDateTime?, now: LocalDateTime): Boolean =
    lastLoad != null && (lastLoad.truncatedTo(ChronoUnit.HOURS) != now.truncatedTo(ChronoUnit.HOURS) ||
        Duration.between(lastLoad, now).abs() >= Duration.ofMinutes(10))

/** The figures are for another place than the user's: say so instead of showing them as local. */
@Composable
private fun LocationNotice(isEnglish: Boolean, info: UvCurrentInfo) {
    val place = info.locationName
    val text = when {
        info.locationSource == LocationSource.DEFAULT && isEnglish ->
            "Your location could not be found, so these figures are for $place."
        info.locationSource == LocationSource.DEFAULT ->
            "No se ha podido encontrar tu ubicación, así que estos datos son de $place."
        isEnglish -> "Your location could not be found. These figures are for the last known place: $place."
        else -> "No se ha podido encontrar tu ubicación. Estos datos son del último lugar conocido: $place."
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
    ) {
        Text(
            text = text + if (isEnglish) " Check that location is on and allowed." else " Revisa que la ubicación esté activada y permitida.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

/** Shown instead of the index when there is no forecast for today: a 0 would read as "no risk". */
@Composable
private fun NoDataNotice(isEnglish: Boolean, isLoading: Boolean, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (isEnglish) "No UV data for today" else "Sin datos de UV de hoy",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isEnglish) "The forecast could not be downloaded. Check your connection and try again."
                else "No se ha podido descargar la previsión. Revisa la conexión y vuelve a intentarlo.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onRetry,
            enabled = !isLoading,
            modifier = Modifier.heightIn(min = 52.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = when {
                    isLoading && isEnglish -> "Downloading…"
                    isLoading -> "Descargando…"
                    isEnglish -> "Try again"
                    else -> "Reintentar"
                },
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** Two columns side by side on wide screens; stacked in the parent column otherwise. */
@Composable
private fun ColumnScope.AdaptivePanes(
    isWide: Boolean,
    first: @Composable ColumnScope.() -> Unit,
    second: @Composable ColumnScope.() -> Unit
) {
    if (isWide) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(Modifier.weight(0.42f), horizontalAlignment = Alignment.CenterHorizontally, content = first)
            Column(Modifier.weight(0.58f), horizontalAlignment = Alignment.CenterHorizontally, content = second)
        }
    } else {
        first()
        second()
    }
}
