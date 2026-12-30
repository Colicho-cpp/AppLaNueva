package com.tomas.lanueva.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomas.lanueva.data.catalog.CatalogRepository
import com.tomas.lanueva.data.catalog.ProductWithPrice
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class CatalogViewModel @Inject constructor(repository: CatalogRepository) : ViewModel() {
    /** null mientras se lee la base. */
    val products: StateFlow<List<ProductWithPrice>?> = repository.observeProducts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
