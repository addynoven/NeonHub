package neonhub.screentest

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import io.mockk.mockk

/**
 * For a screen that asks `metroViewModel()` for its view model: hands it [viewModel], a fake or a real one built on
 * fakes, without any change to the screen.
 */
@Composable
inline fun <reified VM : ViewModel> WithViewModel(viewModel: VM, noinline content: @Composable () -> Unit) {
    val owner = remember(viewModel) { ownerOf(viewModel, VM::class.java) }
    CompositionLocalProvider(
        LocalViewModelStoreOwner provides owner,
        LocalMetroViewModelFactory provides remember { mockk() },
        content = content,
    )
}

fun <VM : ViewModel> ownerOf(viewModel: VM, type: Class<VM>): ViewModelStoreOwner {
    val owner = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }
    val factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = viewModel as T
    }
    ViewModelProvider(owner, factory)[type]
    return owner
}
