package com.tuxy.airo.feature.wallet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tuxy.airo.core.model.WalletCard
import com.tuxy.airo.core.model.WalletCardType
import com.tuxy.airo.core.model.WalletCodeFormat
import com.tuxy.airo.data.wallet.WalletRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WalletViewModel(private val repository: WalletRepository) : ViewModel() {
    val cards: StateFlow<List<WalletCard>> = repository.cards.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    fun add(
        type: WalletCardType,
        title: String,
        subtitle: String,
        code: String,
        format: WalletCodeFormat,
    ) {
        if (title.isBlank() || code.isBlank()) return
        viewModelScope.launch {
            repository.add(
                WalletCard(
                    type = type,
                    title = title.trim(),
                    subtitle = subtitle.trim(),
                    code = code.trim(),
                    format = format,
                ),
            )
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch { repository.delete(id) }
    }

    fun move(id: Long, delta: Int) {
        viewModelScope.launch { repository.move(cards.value, id, delta) }
    }

    class Factory(private val repository: WalletRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            WalletViewModel(repository) as T
    }
}
