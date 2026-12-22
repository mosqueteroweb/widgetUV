package com.hermes.widgetuv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.hermes.widgetuv.data.api.OpenMeteoClient
import com.hermes.widgetuv.ui.theme.card
import com.hermes.widgetuv.data.model.Place
import kotlinx.coroutines.delay

private sealed interface Search {
    data object Idle : Search
    data object Running : Search
    data object Failed : Search
    data class Found(val places: List<Place>) : Search
}

/** My location, or a town searched by name. */
@Composable
internal fun PlaceScreen(
    chosen: Place?,
    recent: List<Place>,
    isEnglish: Boolean,
    onBack: () -> Unit,
    onChoose: (Place?) -> Unit
) {
    val client = remember { OpenMeteoClient() }
    var query by rememberSaveable { mutableStateOf("") }
    var search by remember { mutableStateOf<Search>(Search.Idle) }

    // Searches when typing stops, so half-written names are not sent.
    LaunchedEffect(query, isEnglish) {
        if (query.trim().length < 2) {
            search = Search.Idle
            return@LaunchedEffect
        }
        delay(600)
        search = Search.Running
        search = client.searchPlaces(query, isEnglish).fold({ Search.Found(it) }, { Search.Failed })
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(Modifier.widthIn(max = 600.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            BackHeader(if (isEnglish) "Choose place" else "Elegir lugar", isEnglish, onBack)

            PlaceList {
                PlaceRow(
                    title = if (isEnglish) "My location" else "Mi ubicación",
                    detail = if (isEnglish) "Approximate, only when you open the app" else "Aproximada, solo al abrir la app",
                    isSelected = chosen == null
                ) { onChoose(null) }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(60) },
                label = { Text(if (isEnglish) "Search for a town" else "Buscar una ciudad") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth()
            )

            when (val state = search) {
                Search.Idle -> Unit
                Search.Running -> Status(if (isEnglish) "Searching…" else "Buscando…")
                Search.Failed -> Status(
                    if (isEnglish) "The search failed. Check your connection and type the name again."
                    else "No se ha podido buscar. Revisa la conexión y vuelve a escribir el nombre."
                )
                is Search.Found ->
                    if (state.places.isEmpty()) {
                        Status(
                            if (isEnglish) "No town found with that name. Check the spelling."
                            else "No hay ninguna ciudad con ese nombre. Revisa cómo está escrito."
                        )
                    } else {
                        Places(if (isEnglish) "Results" else "Resultados", state.places, chosen, onChoose)
                    }
            }

            if (recent.isNotEmpty()) Places(if (isEnglish) "Recently used" else "Usados hace poco", recent, chosen, onChoose)

            Text(
                text = if (isEnglish) "If you choose a town, the app stops using your location. What you type is sent to Open-Meteo to find the town."
                    else "Si eliges una ciudad, la app deja de consultar tu ubicación. Lo que escribes se envía a Open-Meteo para encontrar la ciudad.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun Status(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
private fun Places(title: String, places: List<Place>, chosen: Place?, onChoose: (Place?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CardTitle(title)
        PlaceList {
            places.forEach { place -> PlaceRow(place.name, place.region, place == chosen) { onChoose(place) } }
        }
    }
}

@Composable
private fun PlaceList(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.card
    ) {
        Column { content() }
    }
}

@Composable
private fun PlaceRow(title: String, detail: String, isSelected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        RadioButton(selected = isSelected, onClick = null)
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (detail.isNotEmpty()) {
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
