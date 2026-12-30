package com.tomas.lanueva.ui.catalog

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomas.lanueva.data.catalog.CatalogRepository
import com.tomas.lanueva.data.catalog.Product
import com.tomas.lanueva.data.catalog.ProductPrice
import com.tomas.lanueva.data.catalog.ProductType
import com.tomas.lanueva.data.catalog.UnitType
import com.tomas.lanueva.data.photo.PhotoStore
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

/** Aviso corto para mostrar una sola vez. */
enum class ProductMessage { PHOTO_ERROR, SAVED_ADD_TYPES }

data class ProductForm(
    val loaded: Boolean = false,
    /** Todavía no se guardó nunca: los tipos se pueden cargar recién después. */
    val isNew: Boolean = true,
    val name: String = "",
    val unitType: UnitType = UnitType.UNIT,
    /** Solo dígitos: pesos enteros. */
    val price: String = "",
    val photo: String? = null,
    val originalPhoto: String? = null,
    val showErrors: Boolean = false,
    val confirmDelete: Boolean = false,
    val message: ProductMessage? = null,
    val done: Boolean = false,
) {
    val nameError: Boolean get() = name.isBlank()
    val priceValue: Long? get() = price.toLongOrNull()?.takeIf { it > 0 }
    val priceError: Boolean get() = priceValue == null
}

/** Diálogo de alta/edición de un tipo. `original` null = nuevo. */
data class TypeDialog(
    val original: ProductType? = null,
    val name: String = "",
    val photo: String? = null,
    val confirmDelete: Boolean = false,
)

/**
 * Alta (productId null) o edición de un producto y sus tipos. El producto se lee de la base una
 * sola vez al abrir, para que nada pise lo que se está escribiendo; los tipos se guardan al momento.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = ProductEditViewModel.Factory::class)
class ProductEditViewModel @AssistedInject constructor(
    @Assisted productId: Long?,
    private val repository: CatalogRepository,
    private val photos: PhotoStore,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(productId: Long?): ProductEditViewModel
    }

    private val id = MutableStateFlow(productId)

    private val _form = MutableStateFlow(ProductForm())
    val form: StateFlow<ProductForm> = _form.asStateFlow()

    private val _typeDialog = MutableStateFlow<TypeDialog?>(null)
    val typeDialog: StateFlow<TypeDialog?> = _typeDialog.asStateFlow()

    val types: StateFlow<List<ProductType>> = id
        .flatMapLatest { if (it == null) flowOf(emptyList()) else repository.observeTypes(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val priceHistory: StateFlow<List<ProductPrice>> = id
        .flatMapLatest { if (it == null) flowOf(emptyList()) else repository.observePriceHistory(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var original: Product? = null
    private var saving = false

    init {
        viewModelScope.launch {
            if (productId == null) {
                _form.value = ProductForm(loaded = true)
            } else {
                val item = repository.getProduct(productId) ?: return@launch
                original = item.product
                _form.value = ProductForm(
                    loaded = true,
                    isNew = false,
                    name = item.product.name,
                    unitType = item.product.unitType,
                    price = item.currentPrice?.toString().orEmpty(),
                    photo = item.product.photo,
                    originalPhoto = item.product.photo,
                )
            }
        }
    }

    fun onNameChange(value: String) = _form.update { it.copy(name = value) }
    fun onUnitTypeChange(type: UnitType) = _form.update { it.copy(unitType = type) }
    fun onPriceChange(value: String) = _form.update { it.copy(price = value.filter(Char::isDigit).take(9)) }
    fun messageShown() = _form.update { it.copy(message = null) }

    fun onPhotoPicked(uri: Uri) = viewModelScope.launch {
        val name = importPhoto(uri) ?: return@launch
        discardNewPhoto()
        _form.update { it.copy(photo = name) }
    }

    fun removePhoto() {
        discardNewPhoto()
        _form.update { it.copy(photo = null) }
    }

    /** Al crear, la pantalla queda abierta para cargar los tipos; al editar, vuelve atrás. */
    fun save() {
        val f = _form.value
        val price = f.priceValue
        if (f.nameError || price == null) {
            _form.update { it.copy(showErrors = true) }
            return
        }
        if (saving) return
        saving = true
        viewModelScope.launch {
            val base = original ?: Product(name = "", unitType = f.unitType, createdAt = Instant.EPOCH)
            val savedId = repository.saveProduct(base.copy(name = f.name.trim(), unitType = f.unitType, photo = f.photo), price)
            if (f.originalPhoto != null && f.originalPhoto != f.photo) photos.delete(f.originalPhoto)
            original = repository.getProduct(savedId)?.product
            id.value = savedId
            _form.update {
                it.copy(
                    isNew = false,
                    originalPhoto = f.photo,
                    showErrors = false,
                    message = if (f.isNew) ProductMessage.SAVED_ADD_TYPES else null,
                    done = !f.isNew,
                )
            }
            saving = false
        }
    }

    /** Salir sin guardar: la foto nueva que no se guardó se borra. */
    fun cancel() {
        discardNewPhoto()
        _form.update { it.copy(done = true) }
    }

    fun askDelete() = _form.update { it.copy(confirmDelete = true) }
    fun cancelDelete() = _form.update { it.copy(confirmDelete = false) }

    fun delete() {
        val productId = id.value ?: return
        viewModelScope.launch {
            repository.archiveProduct(productId)
            discardNewPhoto()
            _form.update { it.copy(done = true, confirmDelete = false) }
        }
    }

    // --- Tipos ---

    fun newType() = _typeDialog.update { TypeDialog() }
    fun editType(type: ProductType) = _typeDialog.update { TypeDialog(type, type.name, type.photo) }
    fun onTypeNameChange(value: String) = _typeDialog.update { it?.copy(name = value) }

    fun onTypePhotoPicked(uri: Uri) = viewModelScope.launch {
        val name = importPhoto(uri) ?: return@launch
        if (_typeDialog.value == null) return@launch photos.delete(name)
        discardNewTypePhoto()
        _typeDialog.update { it?.copy(photo = name) }
    }

    fun removeTypePhoto() {
        discardNewTypePhoto()
        _typeDialog.update { it?.copy(photo = null) }
    }

    fun dismissType() {
        discardNewTypePhoto()
        _typeDialog.value = null
    }

    fun saveType() {
        val dialog = _typeDialog.value ?: return
        val productId = id.value ?: return
        val name = dialog.name.trim()
        if (name.isEmpty()) return
        // Se cierra antes de guardar: así un doble toque no crea dos tipos.
        _typeDialog.value = null
        viewModelScope.launch {
            val base = dialog.original ?: ProductType(productId = productId, name = "", createdAt = Instant.EPOCH)
            repository.saveType(base.copy(name = name, photo = dialog.photo))
            val oldPhoto = dialog.original?.photo
            if (oldPhoto != null && oldPhoto != dialog.photo) photos.delete(oldPhoto)
        }
    }

    fun askDeleteType() = _typeDialog.update { it?.copy(confirmDelete = true) }
    fun cancelDeleteType() = _typeDialog.update { it?.copy(confirmDelete = false) }

    fun deleteType() {
        val type = _typeDialog.value?.original ?: return
        dismissType()
        viewModelScope.launch { repository.archiveType(type.id) }
    }

    private suspend fun importPhoto(uri: Uri): String? = photos.import(uri).also { name ->
        if (name == null) _form.update { it.copy(message = ProductMessage.PHOTO_ERROR) }
    }

    private fun discardNewPhoto() {
        val f = _form.value
        if (f.photo != null && f.photo != f.originalPhoto) photos.delete(f.photo)
    }

    private fun discardNewTypePhoto() {
        val dialog = _typeDialog.value ?: return
        if (dialog.photo != null && dialog.photo != dialog.original?.photo) photos.delete(dialog.photo)
    }
}
