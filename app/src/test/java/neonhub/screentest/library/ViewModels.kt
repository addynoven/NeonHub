package neonhub.screentest.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.runtime.result.ResultEventBus
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import io.mockk.mockk

/** `WithViewModel` for a screen that asks for several view models, with the result bus the app's tabs send to. */
@Composable
fun WithViewModels(vararg viewModels: ViewModel, content: @Composable () -> Unit) {
    val owner = remember { ownerOfAll(viewModels) }
    CompositionLocalProvider(
        LocalViewModelStoreOwner provides owner,
        LocalMetroViewModelFactory provides remember { mockk() },
        LocalResultEventBus.provides(remember { ResultEventBus() }),
        content = content,
    )
}

private fun ownerOfAll(viewModels: Array<out ViewModel>): ViewModelStoreOwner {
    val owner = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }
    viewModels.forEach { viewModel ->
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = viewModel as T
        }
        ViewModelProvider(owner, factory)[viewModel.javaClass]
    }
    return owner
}
