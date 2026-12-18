package com.tomas.lanueva.ui.cash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomas.lanueva.data.sales.CashStats
import com.tomas.lanueva.data.sales.CashSummary
import com.tomas.lanueva.data.sales.PaymentMethod
import com.tomas.lanueva.data.sales.SaleWithItems
import com.tomas.lanueva.data.sales.SalesRepository
import com.tomas.lanueva.data.sales.SessionRow
import com.tomas.lanueva.data.sales.cashStats
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

enum class SalesFilter { ALL, TRANSFERS, UNCHECKED }

data class DaySalesUiState(
    val sales: List<SaleWithItems> = emptyList(),
    val stats: CashStats? = null,
    val filter: SalesFilter = SalesFilter.ALL,
    val editing: SaleWithItems? = null,
)

@HiltViewModel(assistedFactory = DaySalesViewModel.Factory::class)
class DaySalesViewModel @AssistedInject constructor(
    @Assisted sessionId: Long,
    private val repository: SalesRepository,
    clock: Clock,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(sessionId: Long): DaySalesViewModel
    }

    private val filter = MutableStateFlow(SalesFilter.ALL)
    private val editingId = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<DaySalesUiState> =
        combine(repository.observeSales(sessionId), filter, editingId) { all, f, editing ->
            DaySalesUiState(
                sales = all.filter { matches(it, f) },
                stats = cashStats(all.map { it.sale }, clock.zone),
                filter = f,
                editing = all.find { it.sale.id == editing },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DaySalesUiState())

    private fun matches(sale: SaleWithItems, filter: SalesFilter): Boolean = when (filter) {
        SalesFilter.ALL -> true
        SalesFilter.TRANSFERS -> sale.sale.paymentMethod == PaymentMethod.TRANSFER && sale.sale.annulledAt == null
        SalesFilter.UNCHECKED -> sale.sale.paymentMethod == PaymentMethod.TRANSFER && sale.sale.annulledAt == null &&
            !sale.sale.transferChecked
    }

    fun setFilter(value: SalesFilter) = filter.update { value }

    fun toggleChecked(sale: SaleWithItems) = viewModelScope.launch {
        repository.setTransferChecked(sale.sale.id, !sale.sale.transferChecked)
    }

    fun edit(sale: SaleWithItems) = editingId.update { sale.sale.id }
    fun dismissEdit() = editingId.update { null }

    fun saveCorrection(amount: Long, method: PaymentMethod) {
        val sale = uiState.value.editing?.sale ?: return
        editingId.value = null
        if (amount == sale.amount && method == sale.paymentMethod) return
        viewModelScope.launch { repository.correctSale(sale.id, amount, method) }
    }

    fun toggleAnnulled() {
        val sale = uiState.value.editing?.sale ?: return
        editingId.value = null
        viewModelScope.launch {
            if (sale.annulledAt == null) repository.annulSale(sale.id) else repository.restoreSale(sale.id)
        }
    }
}

@HiltViewModel(assistedFactory = CashSummaryViewModel.Factory::class)
class CashSummaryViewModel @AssistedInject constructor(
    @Assisted private val sessionId: Long,
    private val repository: SalesRepository,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(sessionId: Long): CashSummaryViewModel
    }

    private val _summary = MutableStateFlow<CashSummary?>(null)
    val summary: StateFlow<CashSummary?> = _summary.asStateFlow()

    /** Se llama cada vez que se muestra la pantalla: al volver de corregir ventas, se recalcula. */
    fun refresh() = viewModelScope.launch { _summary.value = repository.summary(sessionId) }
}

@HiltViewModel
class CashHistoryViewModel @Inject constructor(repository: SalesRepository) : ViewModel() {
    val rows: StateFlow<List<SessionRow>?> = repository.observeSessionRows()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
