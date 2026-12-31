package dev.ysws.queue

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.NightMode
import org.junit.Rule
import org.junit.Test

/**
 * README screenshots: the app's real screens drawn with made-up sample queues.
 * Record with `./gradlew recordPaparazziDebug` (or run the "README screenshots" workflow); images land in
 * app/src/test/snapshots/images/. The README uses copies in docs/screenshots/.
 */
class ScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6.copy(nightMode = NightMode.NIGHT, softButtons = false),
        theme = "android:Theme.Material.NoActionBar",
        maxPercentDifference = 0.1,
    )

    private val updated = 1_798_700_000_000L

    private val sample = listOf(
        Row("Ari", "Hackpad", "", listOf(Stage("Needs review", 54), Stage("With builders", 6, info = true))),
        Row("Ari", "Sprig", "", listOf(Stage("Needs review", 12))),
        Row("Ari", "Onboard", "", listOf(Stage("Needs review", 7), Stage("Second pass", 3))),
        Row("Ari", "Athena", "", listOf(Stage("Needs review", 0))),
    )

    private val states = listOf(
        Row("Ari", "Hackpad", "", listOf(Stage("Needs review", 54)), error = "not signed in", stale = true),
        Row("Ari", "Sprig", "", emptyList(), error = "HTTP 503"),
        Row("Ari", "Athena", "", listOf(Stage("Needs review", 0))),
    )

    @Composable
    private fun Screen(tab: Int, content: @Composable () -> Unit) = CaelestiaTheme("caelestia") {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column {
                TopTabs(tab) {}
                Box(Modifier.weight(1f)) { content() }
            }
        }
    }

    @Test fun reviews() = paparazzi.snapshot { Screen(0) { Reviews(sample, updated, loading = false) {} } }

    @Test fun reviewsStates() = paparazzi.snapshot { Screen(0) { Reviews(states, updated, loading = false) {} } }

    @Test fun settings() = paparazzi.snapshot {
        val store = Store(LocalContext.current)
        Screen(2) { Settings(store, sample) {} }
    }

    @Test fun appearance() = paparazzi.snapshot {
        val store = Store(LocalContext.current)
        Screen(2) { SubPage("Appearance", {}) { Appearance(store) } }
    }

    @Test fun notifications() = paparazzi.snapshot {
        val store = Store(LocalContext.current)
        Screen(2) { SubPage("Notifications", {}) { Pings(store, sample) } }
    }
}
