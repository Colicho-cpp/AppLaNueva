package com.tomas.lanueva.ui.catalog

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomas.lanueva.R
import com.tomas.lanueva.data.catalog.ProductPrice
import com.tomas.lanueva.data.catalog.ProductType
import com.tomas.lanueva.data.catalog.UnitType
import com.tomas.lanueva.ui.WIDE_WINDOW
import com.tomas.lanueva.ui.components.PhotoButtons
import com.tomas.lanueva.ui.components.ProductPhoto
import com.tomas.lanueva.ui.windowWidth
import com.tomas.lanueva.util.formatDateShort
import com.tomas.lanueva.util.formatPesos
import com.tomas.lanueva.util.formatTime
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductEditScreen(
    productId: Long?,
    onDone: () -> Unit,
    viewModel: ProductEditViewModel = hiltViewModel(
        key = "product-$productId",
        creationCallback = { factory: ProductEditViewModel.Factory -> factory.create(productId) },
    ),
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val types by viewModel.types.collectAsStateWithLifecycle()
    val history by viewModel.priceHistory.collectAsStateWithLifecycle()
    val typeDialog by viewModel.typeDialog.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(form.done) { if (form.done) onDone() }
    LaunchedEffect(form.message) {
        val text = when (form.message) {
            ProductMessage.PHOTO_ERROR -> R.string.photo_error
            ProductMessage.SAVED_ADD_TYPES -> R.string.product_saved_add_types
            null -> return@LaunchedEffect
        }
        snackbar.showSnackbar(resources.getString(text))
        viewModel.messageShown()
    }
    BackHandler(onBack = viewModel::cancel)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (form.isNew) R.string.new_product else R.string.edit_product), maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = viewModel::cancel) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
                actions = {
                    if (!form.isNew) {
                        IconButton(onClick = viewModel::askDelete) {
                            Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete))
                        }
                    }
                    Button(onClick = viewModel::save, modifier = Modifier.padding(end = 8.dp)) { Text(stringResource(R.string.save)) }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar, Modifier.imePadding()) },
    ) { padding ->
        if (!form.loaded) return@Scaffold
        // imePadding achica la zona con scroll cuando aparece el teclado, y Compose corre la
        // pantalla hasta el campo en el que se está escribiendo.
        val scroll = Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()
            .verticalScroll(rememberScrollState()).padding(16.dp)
        if (windowWidth() >= WIDE_WINDOW) {
            Row(scroll, horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                ProductFields(form, viewModel, Modifier.weight(1f))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    TypesSection(form.isNew, types, viewModel::newType, viewModel::editType)
                    if (!form.isNew) PriceHistory(history)
                }
            }
        } else {
            Column(scroll, verticalArrangement = Arrangement.spacedBy(24.dp)) {
                ProductFields(form, viewModel, Modifier.fillMaxWidth())
                TypesSection(form.isNew, types, viewModel::newType, viewModel::editType)
                if (!form.isNew) PriceHistory(history)
            }
        }
    }

    if (form.confirmDelete) {
        ConfirmDelete(R.string.delete_product_title, R.string.delete_product_body, viewModel::delete, viewModel::cancelDelete)
    }
    typeDialog?.let { dialog ->
        TypeDialogView(dialog, viewModel)
        if (dialog.confirmDelete) {
            ConfirmDelete(R.string.delete_type_title, R.string.delete_type_body, viewModel::deleteType, viewModel::cancelDeleteType)
        }
    }
}

@Composable
private fun ProductFields(form: ProductForm, viewModel: ProductEditViewModel, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProductPhoto(form.photo, form.name, Modifier.size(96.dp), initialsSize = 32.dp)
            Spacer(Modifier.width(16.dp))
            PhotoButtons(onPicked = viewModel::onPhotoPicked, hasPhoto = form.photo != null, onRemove = viewModel::removePhoto)
        }
        OutlinedTextField(
            value = form.name,
            onValueChange = viewModel::onNameChange,
            label = { Text(stringResource(R.string.product_name)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            isError = form.showErrors && form.nameError,
            supportingText = if (form.showErrors && form.nameError) {
                { Text(stringResource(R.string.name_required)) }
            } else null,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(stringResource(R.string.sold_by), style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val options = listOf(UnitType.UNIT to R.string.by_unit, UnitType.GRAM to R.string.by_grams)
            options.forEachIndexed { index, (type, label) ->
                SegmentedButton(
                    selected = form.unitType == type,
                    onClick = { viewModel.onUnitTypeChange(type) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                ) { Text(stringResource(label)) }
            }
        }
        OutlinedTextField(
            value = form.price,
            onValueChange = viewModel::onPriceChange,
            label = { Text(stringResource(if (form.unitType == UnitType.GRAM) R.string.price_kg else R.string.price_unit)) },
            prefix = { Text("$ ") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            isError = form.showErrors && form.priceError,
            supportingText = {
                Text(stringResource(if (form.showErrors && form.priceError) R.string.price_required else R.string.price_for_all_types))
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TypesSection(isNew: Boolean, types: List<ProductType>, onNew: () -> Unit, onEdit: (ProductType) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.types), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(if (isNew) R.string.types_after_saving else R.string.types_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (isNew) return@Column
        types.forEach { type ->
            Surface(
                onClick = { onEdit(type) },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ProductPhoto(type.photo, type.name, Modifier.size(48.dp), CircleShape, 18.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        type.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(painterResource(R.drawable.ic_edit), null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                }
            }
        }
        OutlinedButton(onClick = onNew, modifier = Modifier.fillMaxWidth()) {
            Icon(painterResource(R.drawable.ic_add), null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.new_type))
        }
    }
}

@Composable
private fun PriceHistory(history: List<ProductPrice>) {
    Column {
        Text(stringResource(R.string.price_history), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.size(8.dp))
        if (history.isEmpty()) Text(stringResource(R.string.price_history_empty))
        val zone = ZoneId.systemDefault()
        history.forEach { price ->
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                val date = price.validFrom.atZone(zone).toLocalDate()
                Text("${formatDateShort(date)} ${formatTime(price.validFrom, zone)}", Modifier.weight(1f))
                Text(formatPesos(price.price), style = MaterialTheme.typography.titleSmall)
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun TypeDialogView(dialog: TypeDialog, viewModel: ProductEditViewModel) {
    AlertDialog(
        onDismissRequest = viewModel::dismissType,
        title = { Text(stringResource(if (dialog.original == null) R.string.new_type else R.string.edit_type)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = dialog.name,
                    onValueChange = viewModel::onTypeNameChange,
                    label = { Text(stringResource(R.string.product_name)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProductPhoto(dialog.photo, dialog.name, Modifier.size(72.dp), CircleShape)
                    Spacer(Modifier.width(16.dp))
                    PhotoButtons(viewModel::onTypePhotoPicked, hasPhoto = dialog.photo != null, onRemove = viewModel::removeTypePhoto)
                }
                if (dialog.original != null) {
                    TextButton(onClick = viewModel::askDeleteType) {
                        Icon(painterResource(R.drawable.ic_delete), null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.delete))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::saveType, enabled = dialog.name.isNotBlank()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = viewModel::dismissType) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ConfirmDelete(title: Int, body: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(body)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
