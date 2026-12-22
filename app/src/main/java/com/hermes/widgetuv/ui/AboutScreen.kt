package com.hermes.widgetuv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hermes.widgetuv.BuildConfig
import com.hermes.widgetuv.R

private const val SOURCE_URL = "https://github.com/mosqueteroweb/widgetUV"

/** Author and licence, what the figures mean and where the data goes. */
@Composable
internal fun AboutScreen(isEnglish: Boolean, onBack: () -> Unit) {
    fun pick(es: String, en: String) = if (isEnglish) en else es
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(Modifier.widthIn(max = 600.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            BackHeader(pick("Acerca de", "About"), isEnglish, onBack)

            InfoCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Image(
                        painter = painterResource(R.drawable.ic_mosqueteroweb),
                        contentDescription = null,
                        modifier = Modifier.size(56.dp).clip(CircleShape)
                    )
                    Column {
                        Text("Widget UV ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(pick("Por Mosqueteroweb", "By Mosqueteroweb"), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(
                    pick("Es código libre, con licencia GPLv3.", "It is open source, under the GPLv3 licence."),
                    style = MaterialTheme.typography.bodyLarge
                )
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(SOURCE_URL) } },
                    contentPadding = PaddingValues(horizontal = 0.dp)
                ) {
                    Text(pick("Ver el código en GitHub", "See the code on GitHub"))
                }
            }

            InfoCard {
                CardTitle(pick("Qué son las horas de protección", "What the protection hours are"))
                Text(
                    pick(
                        "Son las horas en las que el índice UV previsto llega a 3 o más. Desde ese valor la Organización Mundial de la Salud recomienda protegerse. Es una previsión: las nubes, la altitud y la nieve pueden cambiarla.",
                        "They are the hours when the forecast UV index reaches 3 or more. From that value on, the World Health Organization recommends sun protection. It is a forecast: clouds, altitude and snow can change it."
                    ),
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            InfoCard {
                CardTitle(pick("Tus datos", "Your data"))
                Text(
                    pick(
                        "La app no tiene cuentas, anuncios ni estadísticas. Tu ubicación aproximada, redondeada a 1 km, se envía a Open-Meteo para pedir la previsión.",
                        "The app has no accounts, ads or analytics. Your approximate location, rounded to 1 km, is sent to Open-Meteo to get the forecast."
                    ),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    pick(
                        "El nombre del lugar lo da el servicio de mapas de Android y, si falla, BigDataCloud. Si eliges una ciudad a mano, tu ubicación no se consulta ni se envía.",
                        "The name of the place comes from the Android map service or, if that fails, from BigDataCloud. If you choose a town by hand, your location is neither used nor sent."
                    ),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}
