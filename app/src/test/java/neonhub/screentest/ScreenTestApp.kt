package neonhub.screentest

import android.app.Application
import eu.kanade.domain.ui.UiPreferences
import io.mockk.every
import io.mockk.mockk
import mihon.app.di.AppGraph
import mihon.core.metro.GraphProvider
import tachiyomi.domain.library.service.LibraryPreferences

/**
 * Stands in for [eu.kanade.tachiyomi.App] so nothing of the real app starts: no database, no extensions, no jobs.
 * Screens that read `context.appGraph` get a mock, with preferences that live in memory.
 */
class ScreenTestApp :
    Application(),
    GraphProvider<AppGraph> {

    val preferenceStore = FakePreferenceStore()
    val uiPreferences = UiPreferences(preferenceStore)
    val libraryPreferences = LibraryPreferences(preferenceStore)

    override val graph: AppGraph by lazy {
        mockk<AppGraph>(relaxed = true) {
            every { uiPreferences } returns this@ScreenTestApp.uiPreferences
            every { libraryPreferences } returns this@ScreenTestApp.libraryPreferences
        }
    }
}
