package com.tomas.lanueva.ui.catalog

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomas.lanueva.data.catalog.CatalogRepository
import com.tomas.lanueva.data.catalog.Category
import com.tomas.lanueva.data.catalog.Product
import com.tomas.lanueva.data.catalog.ProductPrice
import com.tomas.lanueva.data.catalog.UnitType
import com.tomas.lanueva.data.photo.PhotoStore
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

data class ProductForm(
    val loaded: Boolean = false,
    val categoryId: Long = 0,
    val name: String = "",
    val unitType: UnitType = UnitType.UNIT,
    /** Solo dígitos: pesos enteros. */
    val price: String = "",
    val photo: String? = null,
    val originalPhoto: String? = null,
    val showErrors: Boolean = false,
    val confirmDelete: Boolean = false,
    val photoError: Boolean = false,
    val done: Boolean = false,
) {
    val nameError: Boolean get() = name.isBlank()
    val priceValue: Long? get() = price.toLongOrNull()?.takeIf { it > 0 }
    val priceError: Boolean get() = priceValue == null
}

/**
 * Alta (productId null, con la categoría de la ruta) o edición de un producto. Se lee de la base
 * una sola vez al abrir, para que nada pise lo que se está escribiendo.
 */
@HiltViewModel(assistedFactory = ProductEditViewModel.Factory::class)
class ProductEditViewModel @AssistedInject constructor(
    @Assisted("categoryId") initialCategoryId: Long?,
    @Assisted("productId") private val productId: Long?,
    private val repository: CatalogRepository,
    private val photos: PhotoStore,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("categoryId") categoryId: Long?,
            @Assisted("productId") productId: Long?,
        ): ProductEditViewModel
    }

    private val _form = MutableStateFlow(ProductForm())
    val form: StateFlow<ProductForm> = _form.asStateFlow()

    val categories: StateFlow<List<Category>> = repository.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val priceHistory: StateFlow<List<ProductPrice>> =
        (if (productId == null) flowOf(emptyList()) else repository.observePriceHistory(productId))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val isNew: Boolean = productId == null

    private var original: Product? = null

    init {
        viewModelScope.launch {
            if (productId == null) {
                _form.value = ProductForm(loaded = true, categoryId = initialCategoryId ?: 0)
            } else {
                val item = repository.getProduct(productId) ?: return@launch
                original = item.product
                _form.value = ProductForm(
                    loaded = true,
                    categoryId = item.product.categoryId,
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
    fun onCategoryChange(id: Long) = _form.update { it.copy(categoryId = id) }
    fun onUnitTypeChange(type: UnitType) = _form.update { it.copy(unitType = type) }
    fun onPriceChange(value: String) = _form.update { it.copy(price = value.filter(Char::isDigit).take(9)) }

    fun onPhotoPicked(uri: Uri) = viewModelScope.launch {
        val name = photos.import(uri) ?: return@launch _form.update { it.copy(photoError = true) }
        discardNewPhoto()
        _form.update { it.copy(photo = name) }
    }

    fun removePhoto() {
        discardNewPhoto()
        _form.update { it.copy(photo = null) }
    }

    fun photoErrorShown() = _form.update { it.copy(photoError = false) }

    fun save() {
        val f = _form.value
        val price = f.priceValue
        if (f.nameError || price == null || f.categoryId == 0L) {
            _form.update { it.copy(showErrors = true) }
            return
        }
        viewModelScope.launch {
            val product = (original ?: Product(categoryId = f.categoryId, name = "", unitType = f.unitType, createdAt = Instant.EPOCH))
                .copy(categoryId = f.categoryId, name = f.name.trim(), unitType = f.unitType, photo = f.photo)
            repository.saveProduct(product, price)
            if (f.originalPhoto != null && f.originalPhoto != f.photo) photos.delete(f.originalPhoto)
            _form.update { it.copy(done = true) }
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
        val id = productId ?: return
        viewModelScope.launch {
            repository.archiveProduct(id)
            discardNewPhoto()
            _form.update { it.copy(done = true, confirmDelete = false) }
        }
    }

    private fun discardNewPhoto() {
        val f = _form.value
        if (f.photo != null && f.photo != f.originalPhoto) photos.delete(f.photo)
    }
}
