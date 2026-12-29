package dev.ysws.queue

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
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

/** Caelestia look: the desktop shell's Material 3 scheme (or the wallpaper's), Rubik, its rounding, spacing and motion. */

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun rubik(w: Int) = Font(R.font.rubik, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val Rubik = FontFamily(listOf(300, 400, 500, 600, 700).map(::rubik))

/** Caelestia shell design tokens (rounding, spacing, padding, motion), matching the desktop shell's defaults. */
object Tokens {
    object Rounding { val small = 12.dp; val normal = 17.dp; val large = 25.dp; val extraLarge = 28.dp }
    object Spacing { val small = 7.dp; val smaller = 10.dp; val normal = 12.dp; val larger = 15.dp; val large = 20.dp }
    object Padding { val small = 5.dp; val smaller = 7.dp; val normal = 10.dp; val larger = 12.dp; val large = 15.dp }
    object Anim {
        // M3 expressive curves the shell uses
        val fastSpatial = CubicBezierEasing(0.42f, 1.67f, 0.21f, 0.90f)
        val defaultSpatial = CubicBezierEasing(0.38f, 1.21f, 0.22f, 1.00f)
        val effects = CubicBezierEasing(0.34f, 0.80f, 0.34f, 1.00f)
        val standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
        fun <T> fast() = tween<T>(350, easing = fastSpatial)
        fun <T> spatial() = tween<T>(500, easing = defaultSpatial)
        fun <T> effect() = tween<T>(200, easing = effects)
    }
}

/** The desktop shell's scheme (dynamic, "content" variant, dark), with every Material 3 role. */
val CaelestiaScheme = darkColorScheme(
    primary = Color(0xFFCAC1EB),
    onPrimary = Color(0xFF322C4D),
    primaryContainer = Color(0xFFA39BC3),
    onPrimaryContainer = Color(0xFF383254),
    inversePrimary = Color(0xFF605A7E),
    secondary = Color(0xFFC9C4D6),
    onSecondary = Color(0xFF312F3D),
    secondaryContainer = Color(0xFF4A4756),
    onSecondaryContainer = Color(0xFFBBB6C8),
    tertiary = Color(0xFFECB8D1),
    onTertiary = Color(0xFF482539),
    tertiaryContainer = Color(0xFFC392AA),
    onTertiaryContainer = Color(0xFF502B3F),
    background = Color(0xFF141315),
    onBackground = Color(0xFFE6E1E5),
    surface = Color(0xFF141315),
    onSurface = Color(0xFFE6E1E5),
    surfaceVariant = Color(0xFF48464D),
    onSurfaceVariant = Color(0xFFC9C5CE),
    surfaceTint = Color(0xFFCAC1EB),
    inverseSurface = Color(0xFFE6E1E5),
    inverseOnSurface = Color(0xFF313033),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF938F98),
    outlineVariant = Color(0xFF48464D),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF3A393B),
    surfaceContainer = Color(0xFF201F22),
    surfaceContainerHigh = Color(0xFF2B292C),
    surfaceContainerHighest = Color(0xFF363437),
    surfaceContainerLow = Color(0xFF1C1B1E),
    surfaceContainerLowest = Color(0xFF0F0E10),
    surfaceDim = Color(0xFF141315)
)

@Composable
fun CaelestiaTheme(palette: String = "caelestia", content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val scheme = if (palette == "wallpaper" && Build.VERSION.SDK_INT >= 31) dynamicDarkColorScheme(ctx) else CaelestiaScheme
    val base = Typography()
    fun TextStyle.r() = copy(fontFamily = Rubik)
    val type = Typography(
        displayLarge = base.displayLarge.r(), displayMedium = base.displayMedium.r(), displaySmall = base.displaySmall.r(),
        headlineLarge = base.headlineLarge.r(), headlineMedium = base.headlineMedium.r(), headlineSmall = base.headlineSmall.r(),
        titleLarge = base.titleLarge.r(), titleMedium = base.titleMedium.r(), titleSmall = base.titleSmall.r(),
        bodyLarge = base.bodyLarge.r(), bodyMedium = base.bodyMedium.r(), bodySmall = base.bodySmall.r(),
        labelLarge = base.labelLarge.r(), labelMedium = base.labelMedium.r(), labelSmall = base.labelSmall.r(),
    )
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(Tokens.Rounding.small / 2), small = RoundedCornerShape(Tokens.Rounding.small),
        medium = RoundedCornerShape(Tokens.Rounding.normal), large = RoundedCornerShape(Tokens.Rounding.large),
        extraLarge = RoundedCornerShape(Tokens.Rounding.extraLarge),
    )
    MaterialTheme(colorScheme = scheme, typography = type, shapes = shapes, content = content)
}

/** Press feedback like the shell's StateLayer: a quick expressive squish. */
@Composable
fun Modifier.pressScale(source: MutableInteractionSource, pressed: Float = 0.96f): Modifier {
    val down by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (down) pressed else 1f, Tokens.Anim.fast(), label = "press")
    return this.graphicsLayer { scaleX = s; scaleY = s }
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
    val big = Tokens.Rounding.large; val small = Tokens.Padding.small
    val shape = RoundedCornerShape(if (first) big else small, if (first) big else small, if (last) big else small, if (last) big else small)
    val c = MaterialTheme.colorScheme.surfaceContainer
    val src = remember { MutableInteractionSource() }
    val inner: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(horizontal = Tokens.Padding.large + 3.dp, vertical = Tokens.Padding.large),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Tokens.Spacing.larger), content = content)
    }
    if (onClick != null) Surface(onClick = onClick, shape = shape, color = c, interactionSource = src,
        modifier = modifier.fillMaxWidth().pressScale(src, 0.985f)) { inner() }
    else Surface(shape = shape, color = c, modifier = modifier.fillMaxWidth()) { inner() }
}

@Composable
fun RowText(text: String, sub: String?, modifier: Modifier) {
    Column(modifier) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        if (!sub.isNullOrEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
    }
}
