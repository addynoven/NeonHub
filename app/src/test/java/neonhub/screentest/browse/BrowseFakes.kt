package neonhub.screentest.browse

import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import neonhub.screentest.ScreenTestApp

/** Source rows ask the installed extensions whether a source is for adults. None are installed here. */
fun ScreenTestApp.stubExtensionManagers() {
    every { graph.mangaExtensionManager } returns mockk(relaxed = true) {
        every { loadedExtensionsFlow } returns MutableStateFlow(emptyList())
    }
    every { graph.animeExtensionManager } returns mockk(relaxed = true) {
        every { loadedExtensionsFlow } returns MutableStateFlow(emptyList())
    }
}
