package com.tomas.lanueva.ui.sale

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomas.lanueva.data.backup.BackupExporter
import com.tomas.lanueva.data.catalog.CatalogRepository
import com.tomas.lanueva.data.catalog.ProductType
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
    val products: List<ProductWithPrice> = emptyList(),
    /** Último producto tocado: se muestran sus tipos. */
    val selected: ProductWithPrice? = null,
    val types: List<ProductType> = emptyList(),
    val draft: SaleDraft = SaleDraft(),
    /** Línea para la que se está eligiendo la cantidad en el diálogo. */
    val quantityFor: DraftItem? = null,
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
    private val selectedProduct = MutableStateFlow<Long?>(null)
    private val quantityFor = MutableStateFlow<DraftItem?>(null)
    private val confirmClose = MutableStateFlow(false)
    private val events = Channel<SaleEvent>(Channel.BUFFERED)
    val eventFlow = events.receiveAsFlow()

    // Evita guardar dos veces la misma venta con un doble toque.
    private val saving = Mutex()

    // La última venta guardada, para que "Deshacer" devuelva sus datos a la pantalla.
    private var lastSaved: Pair<Long, SaleDraft>? = null

    private val session = sales.observeOpenSession().map { Loaded(it) }
    private val products = catalog.observeProducts()
    private val types = selectedProduct.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else catalog.observeTypes(id)
    }

    private val ui = combine(draft, quantityFor, confirmClose) { d, q, c -> Triple(d, q, c) }

    val uiState: StateFlow<SaleUiState> =
        combine(session, products, selectedProduct, types, ui) { s, prods, selectedId, types, (d, q, c) ->
            SaleUiState(
                loading = false,
                session = s.session,
                sessionIsStale = s.session != null && s.session.date != LocalDate.now(clock),
                products = prods,
                selected = prods.find { it.product.id == selectedId },
                types = types.filter { it.productId == selectedId },
                draft = d,
                quantityFor = q,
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
            resetSale()
            events.send(SaleEvent.CashClosed(id))
        }
    }

    fun digits(value: String) = draft.update { it.appendDigits(value) }
    fun backspace() = draft.update { it.backspace() }
    fun clearAmount() = draft.update { it.clearTyped() }
    fun clearSale() = resetSale()

    private fun resetSale() {
        draft.value = SaleDraft()
        selectedProduct.value = null
    }

    /** Suma uno (o pide los gramos) sin tipo elegido, y muestra los tipos por si se quiere aclarar. */
    fun tapProduct(item: ProductWithPrice) {
        val line = item.toLine() ?: return
        selectedProduct.value = item.product.id
        addOrAsk(line)
    }

    /**
     * Si hay cantidad sin tipo ("3 facturas"), toda pasa a ser de este tipo. Si no, suma de este
     * tipo directamente; así también se arman ventas mezcladas.
     */
    fun tapType(type: ProductType) {
        val item = uiState.value.selected ?: return
        val untyped = draft.value.untypedLine(item.product.id)
        if (untyped != null) {
            draft.update { it.changeType(untyped, type.id, type.name) }
        } else {
            addOrAsk((item.toLine() ?: return).copy(typeId = type.id, typeName = type.name))
        }
    }

    private fun addOrAsk(line: DraftItem) = when (line.unitType) {
        UnitType.UNIT -> draft.update { it.add(line, 1) }
        UnitType.GRAM -> askQuantity(line)
    }

    private fun ProductWithPrice.toLine(): DraftItem? = currentPrice?.let {
        DraftItem(product.id, product.name, product.unitType, product.photo, quantity = 0, unitPrice = it)
    }

    fun increment(line: DraftItem) = draft.update { it.add(line, 1) }
    fun decrement(line: DraftItem) = draft.update { it.add(line, -1) }
    fun removeItem(line: DraftItem) = draft.update { it.remove(line) }

    /** Vuelve la línea a "sin tipo" para elegir otro, y muestra los tipos de ese producto. */
    fun clearType(line: DraftItem) {
        draft.update { it.changeType(line, null, null) }
        selectedProduct.value = line.productId
    }

    fun askQuantity(line: DraftItem) {
        quantityFor.value = line.copy(quantity = draft.value.quantityOf(line))
    }

    fun setQuantity(quantity: Long) {
        val line = quantityFor.value ?: return
        draft.update { it.setQuantity(line, quantity) }
        quantityFor.value = null
    }

    fun dismissQuantity() = quantityFor.update { null }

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
                resetSale()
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
