package com.tomas.lanueva.ui.catalog

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomas.lanueva.R
import com.tomas.lanueva.data.catalog.UnitType
import com.tomas.lanueva.ui.components.PhotoButtons
import com.tomas.lanueva.ui.components.ProductPhoto
import com.tomas.lanueva.util.formatDateShort
import com.tomas.lanueva.util.formatPesos
import com.tomas.lanueva.util.formatTime
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductEditScreen(
    categoryId: Long?,
    productId: Long?,
    onDone: () -> Unit,
    viewModel: ProductEditViewModel = hiltViewModel(
        key = "product-$productId-$categoryId",
        creationCallback = { factory: ProductEditViewModel.Factory -> factory.create(categoryId, productId) },
    ),
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val history by viewModel.priceHistory.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val photoError = stringResource(R.string.photo_error)

    LaunchedEffect(form.done) { if (form.done) onDone() }
    LaunchedEffect(form.photoError) {
        if (form.photoError) {
            snackbar.showSnackbar(photoError)
            viewModel.photoErrorShown()
        }
    }
    BackHandler(onBack = viewModel::cancel)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (viewModel.isNew) R.string.new_product else R.string.edit_product)) },
                navigationIcon = {
                    IconButton(onClick = viewModel::cancel) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
                actions = {
                    if (!viewModel.isNew) {
                        IconButton(onClick = viewModel::askDelete) {
                            Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete))
                        }
                    }
                    TextButton(onClick = viewModel::save) { Text(stringResource(R.string.save)) }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (!form.loaded) return@Scaffold
        Row(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            Column(Modifier.weight(1f).widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProductPhoto(form.photo, form.name, Modifier.size(120.dp), initialsSize = 40.dp)
                    Spacer(Modifier.width(16.dp))
                    PhotoButtons(onPicked = viewModel::onPhotoPicked, hasPhoto = form.photo != null, onRemove = viewModel::removePhoto)
                }
                OutlinedTextField(
                    value = form.name,
                    onValueChange = viewModel::onNameChange,
                    label = { Text(stringResource(R.string.product_name)) },
                    singleLine = true,
                    isError = form.showErrors && form.nameError,
                    supportingText = if (form.showErrors && form.nameError) {
                        { Text(stringResource(R.string.name_required)) }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                )
                CategoryPicker(
                    categories = categories.map { it.id to it.name },
                    selectedId = form.categoryId,
                    onSelect = viewModel::onCategoryChange,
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
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = form.showErrors && form.priceError,
                    supportingText = if (form.showErrors && form.priceError) {
                        { Text(stringResource(R.string.price_required)) }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (!viewModel.isNew) {
                Column(Modifier.weight(1f)) {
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
        }
    }

    if (form.confirmDelete) {
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            title = { Text(stringResource(R.string.delete_product_title)) },
            text = { Text(stringResource(R.string.delete_product_body)) },
            confirmButton = { TextButton(onClick = viewModel::delete) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton(onClick = viewModel::cancelDelete) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryPicker(categories: List<Pair<Long, String>>, selectedId: Long, onSelect: (Long) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = categories.find { it.first == selectedId }?.second.orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.category)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            categories.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = {
                    onSelect(id)
                    expanded = false
                })
            }
        }
    }
}
