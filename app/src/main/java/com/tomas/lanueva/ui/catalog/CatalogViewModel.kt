package com.tomas.lanueva.ui.catalog

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomas.lanueva.data.catalog.CatalogRepository
import com.tomas.lanueva.data.catalog.Category
import com.tomas.lanueva.data.catalog.ProductWithPrice
import com.tomas.lanueva.data.photo.PhotoStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

/** Diálogo de alta/edición de categoría. `id` 0 = nueva. */
data class CategoryDialog(
    val id: Long = 0,
    val name: String = "",
    val photo: String? = null,
    val originalPhoto: String? = null,
    val confirmDelete: Boolean = false,
)

data class CatalogUiState(
    val categories: List<Category> = emptyList(),
    val selectedId: Long? = null,
    val products: List<ProductWithPrice> = emptyList(),
    val dialog: CategoryDialog? = null,
    val photoError: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CatalogViewModel @Inject constructor(
    private val repository: CatalogRepository,
    private val photos: PhotoStore,
) : ViewModel() {
    private val selected = MutableStateFlow<Long?>(null)
    private val dialog = MutableStateFlow<CategoryDialog?>(null)
    private val photoError = MutableStateFlow(false)

    private val categories = repository.observeCategories()

    // Si no se eligió ninguna (o la elegida se eliminó), se muestra la primera.
    private val effectiveSelected = combine(categories, selected) { list, id ->
        list.find { it.id == id }?.id ?: list.firstOrNull()?.id
    }

    private val products = effectiveSelected.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.observeProducts(id)
    }

    val uiState: StateFlow<CatalogUiState> =
        combine(categories, effectiveSelected, products, dialog, photoError) { cats, sel, prods, dlg, err ->
            CatalogUiState(cats, sel, prods, dlg, err)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CatalogUiState())

    fun select(categoryId: Long) = selected.update { categoryId }

    fun newCategory() = dialog.update { CategoryDialog() }

    fun editCategory(category: Category) = dialog.update {
        CategoryDialog(category.id, category.name, category.photo, category.photo)
    }

    fun onNameChange(name: String) = dialog.update { it?.copy(name = name) }

    fun onPhotoPicked(uri: Uri) = viewModelScope.launch {
        val name = photos.import(uri)
        if (name == null) {
            photoError.value = true
            return@launch
        }
        val current = dialog.value ?: return@launch photos.delete(name)
        discardIfNew(current.photo, current.originalPhoto)
        dialog.update { it?.copy(photo = name) }
    }

    fun removePhoto() {
        val current = dialog.value ?: return
        discardIfNew(current.photo, current.originalPhoto)
        dialog.update { it?.copy(photo = null) }
    }

    fun photoErrorShown() = photoError.update { false }

    fun dismissDialog() {
        val current = dialog.value ?: return
        discardIfNew(current.photo, current.originalPhoto)
        dialog.value = null
    }

    fun saveCategory() {
        val current = dialog.value ?: return
        val name = current.name.trim()
        if (name.isEmpty()) return
        viewModelScope.launch {
            val existing = if (current.id == 0L) null else repository.getCategory(current.id)
            val category = existing?.copy(name = name, photo = current.photo)
                ?: Category(name = name, photo = current.photo, createdAt = Instant.EPOCH)
            val id = repository.saveCategory(category)
            if (current.originalPhoto != null && current.originalPhoto != current.photo) {
                photos.delete(current.originalPhoto)
            }
            dialog.value = null
            selected.value = id
        }
    }

    fun askDelete() = dialog.update { it?.copy(confirmDelete = true) }

    fun cancelDelete() = dialog.update { it?.copy(confirmDelete = false) }

    fun deleteCategory() {
        val current = dialog.value ?: return
        viewModelScope.launch {
            repository.archiveCategory(current.id)
            discardIfNew(current.photo, current.originalPhoto)
            dialog.value = null
        }
    }

    /** Borra una foto recién elegida que no llegó a guardarse. */
    private fun discardIfNew(photo: String?, original: String?) {
        if (photo != null && photo != original) photos.delete(photo)
    }
}
