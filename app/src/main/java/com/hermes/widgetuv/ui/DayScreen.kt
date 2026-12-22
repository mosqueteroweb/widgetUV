package com.hermes.widgetuv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hermes.widgetuv.R
import com.hermes.widgetuv.ui.theme.card
import com.hermes.widgetuv.data.location.LocationProblem
import com.hermes.widgetuv.data.model.DayUv
import com.hermes.widgetuv.data.model.LocationSource
import com.hermes.widgetuv.data.model.UvRiskLevel
import com.hermes.widgetuv.data.model.UvSnapshot
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Main screen: when to protect yourself today or tomorrow. */
@Composable
internal fun DayScreen(
    snapshot: UvSnapshot,
    isEnglish: Boolean,
    isLoading: Boolean,
    problem: LocationProblem?,
    hasFailed: Boolean,
    onRefresh: () -> Unit,
    onSolveLocation: () -> Unit,
    onChoosePlace: () -> Unit,
    onAbout: () -> Unit,
    onToggleLanguage: () -> Unit
) {
    val texts = UvTexts(isEnglish)
    var showsTomorrow by rememberSaveable { mutableStateOf(false) }
    val day = if (showsTomorrow) snapshot.tomorrow else snapshot.today
    val isWide = LocalConfiguration.current.screenWidthDp >= 600

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Header(snapshot, isEnglish, isLoading, onRefresh, onChoosePlace, onToggleLanguage)
        DayTabs(showsTomorrow, isEnglish) { showsTomorrow = it }

        if (!isLoading && problem != null) {
            LocationNotice(isEnglish, snapshot, problem, onSolveLocation, onChoosePlace)
        }

        if (day == null) {
            NoDataNotice(isEnglish, isLoading, showsTomorrow, onRefresh)
        } else {
            AdaptivePanes(
                isWide = isWide,
                first = {
                    if (showsTomorrow) {
                        Headline(texts.tomorrowTitle(day), texts.tomorrowSubtitle(day, snapshot.today), day)
                    } else {
                        Headline(texts.title(snapshot), texts.subtitle(snapshot), day)
                    }
                    Tiles(snapshot, day, showsTomorrow, isEnglish, texts)
                    if (isWide) Advice(snapshot, day, showsTomorrow, isEnglish, texts)
                },
                second = {
                    ChartCard(day, snapshot.now.takeUnless { showsTomorrow }, isEnglish, texts)
                    if (!isWide) Advice(snapshot, day, showsTomorrow, isEnglish, texts)
                }
            )
        }
        Footer(snapshot, isEnglish, isLoading, hasFailed, onAbout)
    }
}

@Composable
private fun Header(
    snapshot: UvSnapshot,
    isEnglish: Boolean,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onChoosePlace: () -> Unit,
    onToggleLanguage: () -> Unit
) {
    val place = snapshot.placeName.ifBlank { if (isEnglish) "Choose place" else "Elegir lugar" }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClickLabel = if (isEnglish) "Change place" else "Cambiar de lugar", onClick = onChoosePlace)
        ) {
            Icon(painterResource(R.drawable.ic_place), contentDescription = null)
            Text(
                text = place,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(painterResource(R.drawable.ic_expand), contentDescription = null)
        }
        Surface(
            onClick = onRefresh,
            enabled = !isLoading,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(48.dp).semantics {
                contentDescription = when {
                    isLoading && isEnglish -> "Updating"
                    isLoading -> "Actualizando"
                    isEnglish -> "Update"
                    else -> "Actualizar"
                }
            }
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isLoading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                else Icon(painterResource(R.drawable.ic_refresh), contentDescription = null)
            }
        }
        Surface(
            onClick = onToggleLanguage,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) {
                contentDescription =
                    if (isEnglish) "Language: English. Switch to Spanish" else "Idioma: español. Cambiar a inglés"
            }
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                Text(if (isEnglish) "🇬🇧 EN" else "🇪🇸 ES", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DayTabs(showsTomorrow: Boolean, isEnglish: Boolean, onSelect: (Boolean) -> Unit) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.fillMaxWidth().padding(4.dp).selectableGroup()) {
            listOf(false, true).forEach { tomorrow ->
                val isSelected = tomorrow == showsTomorrow
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .selectable(selected = isSelected, role = Role.Tab) { onSelect(tomorrow) }
                ) {
                    Text(
                        text = when {
                            tomorrow && isEnglish -> "Tomorrow"
                            tomorrow -> "Mañana"
                            isEnglish -> "Today"
                            else -> "Hoy"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** The answer, on the colour of the highest level of the day. */
@Composable
private fun Headline(title: String, subtitle: String, day: DayUv) {
    val background = UvRiskLevel.fromValue(day.max).color.copy(alpha = 0.28f)
        .compositeOver(MaterialTheme.colorScheme.card)
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = background) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = title,
                fontSize = 34.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )
            if (subtitle.isNotEmpty()) {
                Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun Tiles(snapshot: UvSnapshot, day: DayUv, showsTomorrow: Boolean, isEnglish: Boolean, texts: UvTexts) {
    val now = snapshot.currentUv
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!showsTomorrow && now != null) {
            Tile(texts.nowLabel(snapshot), now, texts.nowHint(snapshot), isEnglish, texts)
        }
        val label = when {
            showsTomorrow && isEnglish -> "Tomorrow's peak"
            showsTomorrow -> "Máximo de mañana"
            isEnglish -> "Today's peak"
            else -> "Máximo de hoy"
        }
        Tile(label, day.max, texts.peakHint(day), isEnglish, texts)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun androidx.compose.foundation.layout.RowScope.Tile(
    label: String,
    value: Double,
    hint: String,
    isEnglish: Boolean,
    texts: UvTexts
) {
    val level = UvRiskLevel.fromValue(value)
    InfoCard(Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // The badge goes below the number when both do not fit, instead of being cut.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(texts.uv(value), fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold)
            Surface(shape = RoundedCornerShape(8.dp), color = level.color, modifier = Modifier.align(Alignment.CenterVertically)) {
                Text(
                    text = level.getLabel(isEnglish),
                    color = level.badgeTextColor,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Advice(snapshot: UvSnapshot, day: DayUv, showsTomorrow: Boolean, isEnglish: Boolean, texts: UvTexts) {
    InfoCard {
        CardTitle(if (isEnglish) "What to do" else "Qué hacer")
        Text(
            text = if (showsTomorrow) texts.tomorrowAdvice(day) else texts.advice(snapshot.status, day.max),
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

@Composable
private fun Footer(snapshot: UvSnapshot, isEnglish: Boolean, isLoading: Boolean, hasFailed: Boolean, onAbout: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (snapshot.hasData) {
            val time = Instant.ofEpochMilli(snapshot.downloadedAt).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern(if (snapshot.ageDays == 0) "H:mm" else "d/M, H:mm"))
            val failed = hasFailed && !isLoading
            Text(
                text = when {
                    failed && isEnglish -> "Could not update. This is the forecast from $time."
                    failed -> "No se ha podido actualizar. Esta es la previsión de las $time.".takeIf { snapshot.ageDays == 0 }
                        ?: "No se ha podido actualizar. Esta es la previsión del $time."
                    isEnglish -> "Updated: $time. Data from Open-Meteo."
                    else -> "Actualizado: $time. Datos de Open-Meteo."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        TextButton(onClick = onAbout) { Text(if (isEnglish) "About Widget UV" else "Acerca de Widget UV") }
    }
}

/** The figures may be for another place than the user's: say why, and offer the way out. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocationNotice(
    isEnglish: Boolean,
    snapshot: UvSnapshot,
    problem: LocationProblem,
    onSolve: () -> Unit,
    onChoosePlace: () -> Unit
) {
    fun pick(es: String, en: String) = if (isEnglish) en else es
    val (reason, action) = when (problem) {
        LocationProblem.NO_PERMISSION ->
            pick("La app no tiene permiso de ubicación.", "The app is not allowed to use your location.") to
                pick("Dar permiso", "Allow it")
        LocationProblem.TURNED_OFF ->
            pick("La ubicación del móvil está apagada.", "Location is turned off on your phone.") to
                pick("Encenderla", "Turn it on")
        LocationProblem.NOT_FOUND ->
            pick("El móvil no ha encontrado tu ubicación.", "Your phone could not find your location.") to
                pick("Reintentar", "Try again")
    }
    val place = snapshot.placeName
    val whose = if (snapshot.source == LocationSource.DEFAULT) {
        pick("Estos datos son de $place.", "These figures are for $place.")
    } else {
        pick("Estos datos son del último lugar conocido: $place.", "These figures are for the last known place: $place.")
    }
    val color = MaterialTheme.colorScheme.onSecondaryContainer
    InfoCard(color = MaterialTheme.colorScheme.secondaryContainer) {
        Text("$reason $whose", style = MaterialTheme.typography.bodyMedium, color = color)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            listOf(action to onSolve, pick("Elegir una ciudad", "Choose a town") to onChoosePlace).forEach { (label, onClick) ->
                TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 0.dp)) {
                    Text(label, color = color, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Shown instead of the forecast when there is none: a 0 would read as "no risk". */
@Composable
private fun NoDataNotice(isEnglish: Boolean, isLoading: Boolean, isTomorrow: Boolean, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator()
            Text(if (isEnglish) "Downloading the forecast…" else "Descargando la previsión…", style = MaterialTheme.typography.bodyLarge)
        } else {
            Text(
                text = when {
                    isTomorrow && isEnglish -> "No UV data for tomorrow"
                    isTomorrow -> "Sin datos de UV de mañana"
                    isEnglish -> "No UV data for today"
                    else -> "Sin datos de UV de hoy"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (isEnglish) "The forecast could not be downloaded. Check your connection and try again."
                    else "No se ha podido descargar la previsión. Revisa la conexión y vuelve a intentarlo.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 420.dp)
            )
            Button(onClick = onRetry, modifier = Modifier.heightIn(min = 52.dp)) {
                Text(if (isEnglish) "Try again" else "Reintentar", fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Two columns side by side on wide screens (inner screen of a foldable, tablets); stacked otherwise. */
@Composable
private fun AdaptivePanes(
    isWide: Boolean,
    first: @Composable ColumnScope.() -> Unit,
    second: @Composable ColumnScope.() -> Unit
) {
    val spacing = Arrangement.spacedBy(14.dp)
    if (isWide) {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.weight(0.45f), verticalArrangement = spacing, content = first)
            Column(Modifier.weight(0.55f), verticalArrangement = spacing, content = second)
        }
    } else {
        Column(verticalArrangement = spacing) {
            first()
            second()
        }
    }
}
