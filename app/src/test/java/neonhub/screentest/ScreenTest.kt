package neonhub.screentest

import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.github.takahirom.roborazzi.roborazziSystemPropertyTaskType
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.R
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import mihon.core.navigation.LocalNavigator
import mihon.core.navigation.Navigator
import org.junit.Rule
import org.junit.rules.TestRule
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import tachiyomi.core.common.i18n.stringResource
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.Locale
import java.util.TimeZone
import kotlin.time.Clock

/** The same phone for every run: English, UTC, fake covers, no network, and an activity to draw into. */
internal class ScreenTestEnvironment : TestWatcher() {
    private lateinit var locale: Locale
    private lateinit var zone: TimeZone
    private var proxies: ProxySelector? = null

    override fun starting(description: Description) = setUp()

    override fun finished(description: Description) = tearDown()

    fun setUp() {
        locale = Locale.getDefault()
        zone = TimeZone.getDefault()
        proxies = ProxySelector.getDefault()
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        // Anything that does try to connect fails at once
        ProxySelector.setDefault(
            object : ProxySelector() {
                override fun select(uri: URI) =
                    listOf(Proxy(Proxy.Type.HTTP, InetSocketAddress.createUnresolved("no.network.invalid", 9)))

                override fun connectFailed(uri: URI, sa: SocketAddress, ioe: java.io.IOException) = Unit
            },
        )
        val app = ApplicationProvider.getApplicationContext<ScreenTestApp>()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        // For a screen made of Android views, which takes its colours and widgets from the activity, as in the app
        shadowOf(app.packageManager).addOrUpdateActivity(
            ActivityInfo().apply {
                name = AppCompatActivity::class.java.name
                packageName = app.packageName
                theme = R.style.Theme_Tachiyomi
            },
        )
        FakeCovers.install(app)
    }

    fun tearDown() {
        unmockkObject(Clock.System)
        Locale.setDefault(locale)
        TimeZone.setDefault(zone)
        ProxySelector.setDefault(proxies)
    }
}

/**
 * Base of the screen tests. They are JUnit 4 (Robolectric and the Compose rule need it) and run with the other unit
 * tests. [show] draws a screen; [snapshot] compares it with the stored pictures in light and dark.
 */
@RunWith(RobolectricTestRunner::class)
abstract class ScreenTest(activity: Class<out ComponentActivity> = ComponentActivity::class.java) {

    @get:Rule(order = 0)
    val environment: TestRule = ScreenTestEnvironment()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule(activity)

    val app: ScreenTestApp get() = ApplicationProvider.getApplicationContext()

    val navigator: Navigator = mockk(relaxed = true)

    private var dark by mutableStateOf(false)

    fun string(resource: StringResource, vararg args: Any): String = app.stringResource(resource, *args)

    /** Stops Kotlin's clock at [Invented.NOW], for a screen that shows today's date. Undone after the test. */
    fun fixToday() {
        mockkObject(Clock.System)
        every { Clock.System.now() } returns Invented.NOW
    }

    /**
     * Draws [content] in the app's theme. No touch ripples: they fade on the render thread in real time, so a picture
     * taken after a click would differ from run to run.
     */
    @OptIn(ExperimentalMaterial3Api::class)
    fun show(content: @Composable () -> Unit) {
        compose.setContent {
            val night = if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            val configuration = Configuration(LocalConfiguration.current).apply {
                uiMode = uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or night
            }
            CompositionLocalProvider(
                LocalConfiguration provides configuration,
                LocalNavigator provides navigator,
                LocalRippleConfiguration provides null,
            ) {
                TachiyomiPreviewTheme {
                    Surface { content() }
                }
            }
        }
    }

    /**
     * Records or compares `<name>-light.png` and `<name>-dark.png`. The clock stands still while the picture is
     * taken, so whatever keeps moving (a spinner) is caught at the same moment every time. With [wholeScreen] the
     * picture also has the dialogs, sheets and menus that are open in windows of their own.
     */
    @OptIn(ExperimentalRoborazziApi::class)
    fun snapshot(name: String, wholeScreen: Boolean = false, nights: List<Boolean> = listOf(false, true)) {
        compose.mainClock.autoAdvance = false
        for (night in nights) {
            dark = night
            // The clock stands still, so the change is handed to the composition by hand
            Snapshot.sendApplyNotifications()
            compose.mainClock.advanceTimeBy(SETTLE_MILLIS)
            val file = picture("$name-${if (night) "dark" else "light"}")
            if (wholeScreen) {
                captureScreenRoboImage(file, pictureOptions())
            } else {
                compose.onRoot().captureRoboImage(file, pictureOptions())
            }
        }
        dark = false
        compose.mainClock.autoAdvance = true
    }

    private companion object {
        const val SETTLE_MILLIS = 2_000L
    }
}

/** Where the stored picture [name] is, from the module's folder. Same place in record, compare and verify runs. */
fun picture(name: String) = "src/test/screenshots/$name.png"

/**
 * Half size, exact comparison. On a Mac a plain test run compares with the stored pictures; other systems draw text
 * differently, so there a run compares only when asked to (`-Proborazzi.test.verify=true`).
 */
@OptIn(ExperimentalRoborazziApi::class)
fun pictureOptions(): RoborazziOptions {
    val asked = roborazziSystemPropertyTaskType()
    val onMac = System.getProperty("os.name").orEmpty().startsWith("Mac")
    return RoborazziOptions(
        taskType = if (asked == RoborazziTaskType.None && onMac) RoborazziTaskType.Verify else asked,
        recordOptions = RoborazziOptions.RecordOptions(resizeScale = 0.5),
    )
}
