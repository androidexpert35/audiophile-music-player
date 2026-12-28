package com.androidexpert35.audiophilemusicplayer.presentation.screen.common.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Keeps the ViewModels of a layer that is not a navigation destination.
 *
 * They survive a rotation while the layer is open and end with it, exactly as the ViewModels of
 * a page do. Without it they would belong to the activity and keep stale editing state.
 */
class OverlayViewModels : ViewModel() {

    /** Store handed to the layer's content. */
    val store = ViewModelStore()

    /** Ends the layer's ViewModels; safe to call when there are none. */
    fun clear() = store.clear()

    override fun onCleared() = clear()
}

/**
 * Creates the owner that puts a layer's ViewModels in [viewModels].
 *
 * Factories and creation extras stay those of the surrounding owner, so Hilt keeps working.
 *
 * @param viewModels Holder tied to the layer.
 * @return The owner to provide to the layer's content.
 */
@Composable
fun rememberOverlayViewModelStoreOwner(viewModels: OverlayViewModels): ViewModelStoreOwner {
    val parent = checkNotNull(LocalViewModelStoreOwner.current) { "No ViewModelStoreOwner around the overlay" }
    return remember(parent, viewModels) {
        if (parent is HasDefaultViewModelProviderFactory) {
            object : ViewModelStoreOwner, HasDefaultViewModelProviderFactory by parent {
                override val viewModelStore: ViewModelStore get() = viewModels.store
            }
        } else {
            object : ViewModelStoreOwner {
                override val viewModelStore: ViewModelStore get() = viewModels.store
            }
        }
    }
}

/**
 * Remembers the ViewModel holder of a layer.
 *
 * @param key Identity of the layer.
 * @return The holder, retained across rotations.
 */
@Composable
fun rememberOverlayViewModels(key: String): OverlayViewModels = viewModel(key = key)
