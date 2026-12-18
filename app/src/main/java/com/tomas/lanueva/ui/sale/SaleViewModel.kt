package com.tomas.lanueva.ui.sale

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomas.lanueva.data.backup.BackupExporter
import com.tomas.lanueva.data.catalog.CatalogRepository
import com.tomas.lanueva.data.catalog.Category
import com.tomas.lanueva.data.catalog.ProductWithPrice
import com.tomas.lanueva.data.catalog.UnitType
import com.tomas.lanueva.data.sales.CashSession
import com.tomas.lanueva.data.sales.DraftItem
import com.tomas.lanueva.data.sales.PaymentMethod
import com.tomas.lanueva.data.sales.SaleDraft
import com.tomas.lanueva.data.sales.SalesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class SaleUiState(
    val loading: Boolean = true,
    val session: CashSession? = null,
    /** La caja abierta es de otro día (se olvidaron de cerrarla). */
    val sessionIsStale: Boolean = false,
    val categories: List<Category> = emptyList(),
    val selectedCategoryId: Long? = null,
    val products: List<ProductWithPrice> = emptyList(),
    val draft: SaleDraft = SaleDraft(),
    /** Producto por gramos esperando que se elija la cantidad. */
    val gramsFor: DraftItem? = null,
    val confirmClose: Boolean = false,
)

sealed interface SaleEvent {
    data class Saved(val saleId: Long, val amount: Long, val method: PaymentMethod) : SaleEvent
    data object Undone : SaleEvent
    data class CashClosed(val sessionId: Long) : SaleEvent
    data class Backup(val ok: Boolean) : SaleEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SaleViewModel @Inject constructor(
    private val sales: SalesRepository,
    catalog: CatalogRepository,
    private val backup: BackupExporter,
    private val clock: Clock,
) : ViewModel() {
    private val draft = MutableStateFlow(SaleDraft())
    private val selectedCategory = MutableStateFlow<Long?>(null)
    private val gramsFor = MutableStateFlow<DraftItem?>(null)
    private val confirmClose = MutableStateFlow(false)
    private val events = Channel<SaleEvent>(Channel.BUFFERED)
    val eventFlow = events.receiveAsFlow()

    // Evita guardar dos veces la misma venta con un doble toque.
    private val saving = Mutex()

    // La última venta guardada, para que "Deshacer" devuelva sus datos a la pantalla.
    private var lastSaved: Pair<Long, SaleDraft>? = null

    private val session = sales.observeOpenSession().map { Loaded(it) }
    private val categories = catalog.observeCategories()
    private val effectiveCategory = combine(categories, selectedCategory) { list, id ->
        list.find { it.id == id }?.id ?: list.firstOrNull()?.id
    }
    private val products = effectiveCategory.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else catalog.observeProducts(id)
    }

    private val ui = combine(draft, gramsFor, confirmClose) { d, g, c -> Triple(d, g, c) }

    val uiState: StateFlow<SaleUiState> =
        combine(session, categories, effectiveCategory, products, ui) { s, cats, sel, prods, (d, g, c) ->
            SaleUiState(
                loading = false,
                session = s.session,
                sessionIsStale = s.session != null && s.session.date != LocalDate.now(clock),
                categories = cats,
                selectedCategoryId = sel,
                products = prods,
                draft = d,
                gramsFor = g,
                confirmClose = c,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SaleUiState())

    private data class Loaded(val session: CashSession?)

    fun openCash() = viewModelScope.launch { sales.openCash() }

    fun askClose() = confirmClose.update { true }
    fun cancelClose() = confirmClose.update { false }

    fun closeCash() {
        val id = uiState.value.session?.id ?: return
        confirmClose.value = false
        viewModelScope.launch {
            sales.closeCash(id)
            draft.value = SaleDraft()
            events.send(SaleEvent.CashClosed(id))
        }
    }

    fun selectCategory(id: Long) = selectedCategory.update { id }

    fun digits(value: String) = draft.update { it.appendDigits(value) }
    fun backspace() = draft.update { it.backspace() }
    fun clearAmount() = draft.update { it.clearTyped() }
    fun clearSale() = draft.update { SaleDraft() }

    fun tapProduct(item: ProductWithPrice) {
        val price = item.currentPrice ?: return
        val draftItem = DraftItem(
            productId = item.product.id,
            name = item.product.name,
            unitType = item.product.unitType,
            photo = item.product.photo,
            quantity = draft.value.quantityOf(item.product.id),
            unitPrice = price,
        )
        when (item.product.unitType) {
            UnitType.UNIT -> draft.update { it.addUnit(draftItem) }
            UnitType.GRAM -> gramsFor.value = draftItem
        }
    }

    /** Desde la lista de la venta: los de gramos reabren el diálogo, los de unidad suman uno. */
    fun editItem(item: DraftItem) = when (item.unitType) {
        UnitType.UNIT -> draft.update { it.setQuantity(item, item.quantity + 1) }
        UnitType.GRAM -> gramsFor.value = item
    }

    fun decrement(productId: Long) = draft.update { it.decrement(productId) }
    fun removeItem(productId: Long) = draft.update { it.remove(productId) }

    fun setGrams(grams: Long) {
        val item = gramsFor.value ?: return
        draft.update { it.setQuantity(item, grams) }
        gramsFor.value = null
    }

    fun dismissGrams() = gramsFor.update { null }

    /** Tocar Efectivo o MP guarda la venta y deja la pantalla limpia para la siguiente. */
    fun pay(method: PaymentMethod) {
        val session = uiState.value.session ?: return
        val current = draft.value
        if (!current.canPay) return
        viewModelScope.launch {
            saving.withLock {
                if (draft.value != current) return@launch
                val id = sales.saveSale(session.id, current, method)
                lastSaved = id to current
                draft.value = SaleDraft()
                events.send(SaleEvent.Saved(id, current.amount, method))
            }
        }
    }

    fun undo(saleId: Long) = viewModelScope.launch {
        sales.undoSale(saleId)
        val saved = lastSaved
        if (saved != null && saved.first == saleId && draft.value.isEmpty) draft.value = saved.second
        lastSaved = null
        events.send(SaleEvent.Undone)
    }

    fun exportBackup(target: Uri) = viewModelScope.launch {
        events.send(SaleEvent.Backup(backup.export(target)))
    }
}
