package com.tomas.lanueva.ui.catalog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomas.lanueva.R
import com.tomas.lanueva.data.catalog.Category
import com.tomas.lanueva.data.catalog.ProductWithPrice
import com.tomas.lanueva.data.catalog.UnitType
import com.tomas.lanueva.ui.components.PhotoButtons
import com.tomas.lanueva.ui.components.ProductPhoto
import com.tomas.lanueva.util.formatPesos

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    onBack: () -> Unit,
    onAddProduct: (categoryId: Long) -> Unit,
    onEditProduct: (productId: Long) -> Unit,
    viewModel: CatalogViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val photoError = stringResource(R.string.photo_error)
    LaunchedEffect(state.photoError) {
        if (state.photoError) {
            snackbar.showSnackbar(photoError)
            viewModel.photoErrorShown()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.catalog)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            val selected = state.selectedId
            if (selected != null) {
                ExtendedFloatingActionButton(
                    onClick = { onAddProduct(selected) },
                    icon = { Icon(painterResource(R.drawable.ic_add), null) },
                    text = { Text(stringResource(R.string.new_product)) },
                )
            }
        },
    ) { padding ->
        Row(Modifier.padding(padding).fillMaxSize()) {
            CategoryList(
                categories = state.categories,
                selectedId = state.selectedId,
                onSelect = viewModel::select,
                onEdit = viewModel::editCategory,
                onNew = viewModel::newCategory,
                modifier = Modifier.width(300.dp).fillMaxHeight(),
            )
            VerticalDivider()
            Box(Modifier.weight(1f).fillMaxHeight()) {
                when {
                    state.selectedId == null -> CenteredText(stringResource(R.string.select_category))
                    state.products.isEmpty() -> CenteredText(stringResource(R.string.category_empty))
                    else -> ProductGrid(state.products, onEditProduct)
                }
            }
        }
    }

    state.dialog?.let { dialog ->
        CategoryDialogView(
            dialog = dialog,
            onNameChange = viewModel::onNameChange,
            onPhotoPicked = viewModel::onPhotoPicked,
            onRemovePhoto = viewModel::removePhoto,
            onSave = viewModel::saveCategory,
            onDismiss = viewModel::dismissDialog,
            onAskDelete = viewModel::askDelete,
        )
        if (dialog.confirmDelete) {
            AlertDialog(
                onDismissRequest = viewModel::cancelDelete,
                title = { Text(stringResource(R.string.delete_category_title)) },
                text = { Text(stringResource(R.string.delete_category_body)) },
                confirmButton = {
                    TextButton(onClick = viewModel::deleteCategory) { Text(stringResource(R.string.delete)) }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::cancelDelete) { Text(stringResource(R.string.cancel)) }
                },
            )
        }
    }
}

@Composable
private fun CategoryList(
    categories: List<Category>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    onEdit: (Category) -> Unit,
    onNew: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(12.dp)) {
        Text(
            stringResource(R.string.categories),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(categories, key = { it.id }) { category ->
                val selected = category.id == selectedId
                Surface(
                    onClick = { onSelect(category.id) },
                    shape = MaterialTheme.shapes.medium,
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ProductPhoto(category.photo, category.name, Modifier.size(44.dp), CircleShape, 18.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            category.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onEdit(category) }) {
                            Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit_category))
                        }
                    }
                }
            }
        }
        OutlinedButton(onClick = onNew, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Icon(painterResource(R.drawable.ic_add), null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.new_category))
        }
    }
}

@Composable
private fun ProductGrid(products: List<ProductWithPrice>, onEdit: (Long) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(products, key = { it.product.id }) { item ->
            Card(
                onClick = { onEdit(item.product.id) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                ProductPhoto(
                    item.product.photo,
                    item.product.name,
                    Modifier.fillMaxWidth().aspectRatio(1f),
                )
                Column(Modifier.padding(10.dp)) {
                    Text(item.product.name, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                    Text(priceLabel(item), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
fun priceLabel(item: ProductWithPrice): String {
    val price = item.currentPrice ?: return stringResource(R.string.no_price)
    return if (item.product.unitType == UnitType.GRAM) stringResource(R.string.per_kg, formatPesos(price))
    else formatPesos(price)
}

@Composable
private fun CenteredText(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun CategoryDialogView(
    dialog: CategoryDialog,
    onNameChange: (String) -> Unit,
    onPhotoPicked: (android.net.Uri) -> Unit,
    onRemovePhoto: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    onAskDelete: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (dialog.id == 0L) R.string.new_category else R.string.edit_category)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = dialog.name,
                    onValueChange = onNameChange,
                    label = { Text(stringResource(R.string.category_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProductPhoto(dialog.photo, dialog.name, Modifier.size(72.dp), CircleShape)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        PhotoButtons(onPicked = onPhotoPicked, hasPhoto = dialog.photo != null, onRemove = onRemovePhoto)
                    }
                }
                if (dialog.id != 0L) {
                    TextButton(onClick = onAskDelete) {
                        Icon(painterResource(R.drawable.ic_delete), null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.delete), fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(Modifier.height(0.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = dialog.name.isNotBlank()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
