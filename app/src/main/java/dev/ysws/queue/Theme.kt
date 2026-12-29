package dev.ysws.queue

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Caelestia look: Material 3 colours from the wallpaper (Material You), Rubik, big rounded surfaces. */

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun rubik(w: Int) = Font(R.font.rubik, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val Rubik = FontFamily(listOf(300, 400, 500, 600, 700).map(::rubik))

// Fallback when Material You isn't available: the lavender palette from the desktop shell
private val Lavender = darkColorScheme(
    primary = Color(0xFFCDBDFF), onPrimary = Color(0xFF34275E),
    primaryContainer = Color(0xFF4B3E76), onPrimaryContainer = Color(0xFFE8DDFF),
    secondaryContainer = Color(0xFF4A4458), onSecondaryContainer = Color(0xFFE8DEF8),
    error = Color(0xFFFFB4AB),
    background = Color(0xFF141218), surface = Color(0xFF141218),
    surfaceContainerLow = Color(0xFF1D1B20), surfaceContainer = Color(0xFF211F26),
    surfaceContainerHigh = Color(0xFF2B2930), surfaceContainerHighest = Color(0xFF36343B),
    onSurface = Color(0xFFE6E0E9), onSurfaceVariant = Color(0xFFCAC4D0),
    outline = Color(0xFF938F99), outlineVariant = Color(0xFF49454F),
)

@Composable
fun CaelestiaTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val scheme = if (Build.VERSION.SDK_INT >= 31) dynamicDarkColorScheme(ctx) else Lavender
    val base = Typography()
    fun TextStyle.r() = copy(fontFamily = Rubik)
    val type = Typography(
        displayLarge = base.displayLarge.r(), displayMedium = base.displayMedium.r(), displaySmall = base.displaySmall.r(),
        headlineLarge = base.headlineLarge.r(), headlineMedium = base.headlineMedium.r(), headlineSmall = base.headlineSmall.r(),
        titleLarge = base.titleLarge.r(), titleMedium = base.titleMedium.r(), titleSmall = base.titleSmall.r(),
        bodyLarge = base.bodyLarge.r(), bodyMedium = base.bodyMedium.r(), bodySmall = base.bodySmall.r(),
        labelLarge = base.labelLarge.r(), labelMedium = base.labelMedium.r(), labelSmall = base.labelSmall.r(),
    )
    MaterialTheme(colorScheme = scheme, typography = type, content = content)
}

/** Caelestia's settings section label. */
@Composable
fun SectionHeader(text: String, first: Boolean = false) {
    Text(text, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 8.dp, top = if (first) 4.dp else 20.dp, bottom = 8.dp))
}

/** A row in a grouped list: big outer corners on the group's ends, small ones between (Caelestia's first/last). */
@Composable
fun GroupRow(first: Boolean, last: Boolean, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable RowScope.() -> Unit) {
    val big = 22.dp; val small = 5.dp
    val shape = RoundedCornerShape(if (first) big else small, if (first) big else small, if (last) big else small, if (last) big else small)
    val c = MaterialTheme.colorScheme.surfaceContainer
    val inner: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp), content = content)
    }
    if (onClick != null) Surface(onClick = onClick, shape = shape, color = c, modifier = modifier.fillMaxWidth()) { inner() }
    else Surface(shape = shape, color = c, modifier = modifier.fillMaxWidth()) { inner() }
}

@Composable
fun RowText(text: String, sub: String?, modifier: Modifier) {
    Column(modifier) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        if (!sub.isNullOrEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
    }
}
