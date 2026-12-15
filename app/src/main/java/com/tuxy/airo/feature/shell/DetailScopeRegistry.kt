package com.tuxy.airo.feature.shell

import androidx.compose.foundation.ScrollState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner

/**
 * Activity-scoped registry so per-flight detail ViewModels and scroll positions
 * survive configuration changes but are cleared when the activity finishes.
 */
class DetailScopeRegistry : ViewModel() {
    private val owners = linkedMapOf<Long, ViewModelStoreOwner>()
    private val scrolls = mutableMapOf<Long, ScrollState>()

    fun ownerFor(id: Long): ViewModelStoreOwner {
        owners[id]?.let { return it }
        while (owners.size >= MAX_RETAINED) {
            val oldest = owners.keys.firstOrNull() ?: break
            owners.remove(oldest)?.viewModelStore?.clear()
        }
        return object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }.also { owners[id] = it }
    }

    fun scrollFor(id: Long): ScrollState = scrolls.getOrPut(id) { ScrollState(0) }

    override fun onCleared() {
        owners.values.forEach { it.viewModelStore.clear() }
        owners.clear()
        scrolls.clear()
    }

    private companion object {
        const val MAX_RETAINED = 8
    }
}
