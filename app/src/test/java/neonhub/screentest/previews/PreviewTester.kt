package neonhub.screentest.previews

import com.github.takahirom.roborazzi.AndroidComposePreviewTester
import com.github.takahirom.roborazzi.ComposePreviewTester
import com.github.takahirom.roborazzi.ComposePreviewTester.TestParameter.JUnit4TestParameter.AndroidPreviewJUnit4TestParameter
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import io.mockk.every
import io.mockk.mockkObject
import neonhub.screentest.Invented
import neonhub.screentest.ScreenTestEnvironment
import neonhub.screentest.picture
import neonhub.screentest.pictureOptions
import java.io.File
import kotlin.time.Clock

/**
 * Turns every `@Preview` into a picture test (roborazzi { generateComposePreviewRobolectricTests } in
 * app/build.gradle.kts makes the test class). Same phone, fake covers and fixed clock as the other screen tests;
 * pictures go to `src/test/screenshots/previews/`.
 */
@OptIn(ExperimentalRoborazziApi::class)
class PreviewTester(
    private val delegate: AndroidComposePreviewTester = AndroidComposePreviewTester(
        capturer = { parameter ->
            parameter.preview.captureRoboImage(
                filePath = picture("previews/" + File(parameter.filePath).nameWithoutExtension),
                roborazziOptions = pictureOptions(),
                roborazziComposeOptions = parameter.roborazziComposeOptions,
            )
        },
    ),
) : ComposePreviewTester<AndroidPreviewJUnit4TestParameter> by delegate {

    override fun testParameters(): List<AndroidPreviewJUnit4TestParameter> = delegate.testParameters()
        .filterNot { parameter ->
            val name = "${parameter.preview.declaringClass}.${parameter.preview.methodName}"
            LEFT_OUT.keys.any { it in name }
        }

    override fun test(testParameter: AndroidPreviewJUnit4TestParameter) {
        val environment = ScreenTestEnvironment()
        environment.setUp()
        try {
            mockkObject(Clock.System)
            every { Clock.System.now() } returns Invented.NOW
            delegate.test(testParameter)
        } finally {
            environment.tearDown()
        }
    }

    private companion object {
        /** Previews with no picture test, as part of `<file>Kt.<function>`, each with why. */
        val LEFT_OUT = mapOf(
            "EmptyScreen" to "the monster mascot moves; merged while these tests were written, add in a follow-up",
            "neonmanga.feature.mascot" to
                "moves all the time; merged while these tests were written, add in a follow-up",
            "TrackInfoDialogHome" to
                "its DummyTracker is no Manga or AnimeTracker, so the preview crashes, in Android Studio too; " +
                "TrackingSheetScreenTest draws the sheet",
            "AnimeDownloadItemBodyPreview" to "its data names a real show; DownloadQueue tests draw the rows",
            "AnimeEpisodeListItemPreview" to "its data names a real show; the anime title tests draw the rows",
            "ExtensionStoresContentPreview" to "its data names a real store; the settings tests draw the screen",
            "TrackerSearchPreviews" to "its data is random, so the picture differs on every run",
            "LoadingScreen" to "the monster mascot moves; add in a follow-up",
        )
    }
}
