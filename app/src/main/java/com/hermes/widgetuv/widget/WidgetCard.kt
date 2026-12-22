package com.hermes.widgetuv.widget

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.util.TypedValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.hermes.widgetuv.data.LanguageManager
import com.hermes.widgetuv.data.model.UvSnapshot
import com.hermes.widgetuv.data.repository.UvRepository
import com.hermes.widgetuv.ui.MainActivity
import com.hermes.widgetuv.ui.UvTexts

/** What the three sizes share: data, language, card and how the text grows. Each size only draws its content. */
abstract class UvBaseWidget(private val design: DpSize) : GlanceAppWidget() {

    override var stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    // Recompose with the real size of each placed widget, so the text follows the cell size.
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = UvRepository(context)
        // The content reads the forecast from the cache.
        repository.downloadIfMissing()

        provideContent {
            val prefs = currentState<Preferences>()
            // Read again on every refresh: Glance keeps a session alive for up to a minute and does not run
            // provideGlance again meanwhile, so data captured there got stale.
            val snapshot = remember(prefs[WidgetKeys.REFRESH_TRIGGER]) { repository.snapshot() }
            val texts = UvTexts(prefs[WidgetKeys.IS_ENGLISH] ?: LanguageManager.isEnglish(context))
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ColorProvider(Color(0xDD121316)))
                    .cornerRadius(22.dp)
                    .padding(horizontal = PADDING_H.dp, vertical = PADDING_V.dp)
                    .clickable(actionStartActivity<MainActivity>())
                    .semantics { contentDescription = texts.widgetDescription(snapshot) },
                contentAlignment = Alignment.Center
            ) {
                Content(snapshot, texts, WidgetScale.of(LocalContext.current, LocalSize.current, design))
            }
        }
    }

    @Composable
    protected abstract fun Content(snapshot: UvSnapshot, texts: UvTexts, scale: WidgetScale)

    companion object {
        const val PADDING_H = 6
        const val PADDING_V = 8
        val SECONDARY = Color(0xFFB6C2D2)
    }
}

/** Turns the sizes of the design (dp) into the ones of the placed widget. */
class WidgetScale private constructor(private val context: Context, private val factor: Float) {

    fun dp(design: Float): Float = design * factor

    /** Text size that is drawn at exactly [sizeDp], whatever the system font size. */
    fun sp(sizeDp: Float): TextUnit {
        val metrics = context.resources.displayMetrics
        val value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Large font sizes are not linear since Android 14.
            TypedValue.deriveDimension(TypedValue.COMPLEX_UNIT_SP, sizeDp * metrics.density, metrics)
        } else {
            sizeDp / context.resources.configuration.fontScale
        }
        return value.sp
    }

    companion object {
        /**
         * Launchers give larger cells on tablets and foldables: the text grows with them up to 1.7 times.
         * A cell cannot grow with the system font size, so large text is honoured only as far as it fits.
         */
        internal fun factor(size: DpSize, design: DpSize, fontScale: Float): Float {
            if (size.width.value <= 0f || size.height.value <= 0f) return 1f
            val fit = minOf(size.width / design.width, size.height / design.height)
            return minOf(fit, 1.7f * maxOf(fontScale, 1f)).coerceAtLeast(0.7f)
        }

        fun of(context: Context, size: DpSize, design: DpSize) =
            WidgetScale(context, factor(size, design, context.resources.configuration.fontScale))
    }
}

/** One line, as large as [maxSize] (design dp) or as small as needed to fit in [width] (real dp). */
@Composable
internal fun WidgetLine(
    text: String,
    maxSize: Float,
    width: Float,
    scale: WidgetScale,
    color: Color,
    isBold: Boolean = false,
    minSize: Float = 9f
) {
    val paint = Paint().apply {
        textSize = 100f
        typeface = if (isBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }
    val widthPerDp = paint.measureText(text) / 100f
    // 4 % to spare: the launcher rounds sizes to whole pixels.
    val fitting = if (widthPerDp > 0f) width * 0.96f / widthPerDp else Float.MAX_VALUE
    val size = minOf(scale.dp(maxSize), maxOf(fitting, minOf(minSize, scale.dp(minSize))))
    Text(
        text = text,
        maxLines = 1,
        style = TextStyle(
            color = ColorProvider(color),
            fontSize = scale.sp(size),
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal
        )
    )
}

internal val UvTexts.Tone.color: Color
    get() = when (this) {
        UvTexts.Tone.PROTECT -> Color(0xFFFFB547)
        UvTexts.Tone.CALM -> Color(0xFF7CC67F)
        UvTexts.Tone.NEUTRAL -> Color.White
    }
