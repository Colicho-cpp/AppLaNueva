package com.tomas.lanueva.ui.sale

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomas.lanueva.R
import com.tomas.lanueva.data.catalog.ProductType
import com.tomas.lanueva.data.catalog.ProductWithPrice
import com.tomas.lanueva.data.catalog.UnitType
import com.tomas.lanueva.data.sales.DraftItem
import com.tomas.lanueva.data.sales.SaleDraft
import com.tomas.lanueva.data.sales.lineTotal
import com.tomas.lanueva.ui.catalog.priceLabel
import com.tomas.lanueva.ui.components.FitText
import com.tomas.lanueva.ui.components.ProductPhoto
import com.tomas.lanueva.ui.theme.PayColors
import com.tomas.lanueva.util.formatGrams
import com.tomas.lanueva.util.formatPesos
import com.tomas.lanueva.util.formatQuantity

/** Monto grande, de dónde sale, y la diferencia con los productos si se escribió a mano. */
@Composable
fun AmountDisplay(draft: SaleDraft, modifier: Modifier = Modifier, compact: Boolean = false) {
    Surface(modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            FitText(
                formatPesos(draft.amount),
                maxSize = if (compact) 26.sp else 42.sp,
                minSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = if (draft.amount == 0L) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            val difference = draft.difference
            val detail = when {
                difference != null -> stringResource(R.string.products_total, formatPesos(draft.itemsTotal)) +
                    " · " + stringResource(R.string.difference, formatPesos(difference))
                draft.items.isNotEmpty() -> stringResource(R.string.amount_from_products)
                else -> " " // Reserva el renglón: si no, el teclado se movería al tocarlo.
            }
            FitText(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val KEY_ROWS = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("0", "00", "000"))

/** Teclado numérico con 00 y 000 (los precios van en miles), borrar y C para volver al monto de los productos. */
@Composable
fun Keypad(onDigits: (String) -> Unit, onBackspace: () -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier, gap: Dp = 8.dp) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(gap)) {
        Column(Modifier.weight(3f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
            KEY_ROWS.forEach { row ->
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { key ->
                        FilledTonalButton(
                            onClick = { onDigits(key) },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) { FitText(key, maxSize = 26.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
            val colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)
            FilledTonalButton(
                onClick = onBackspace,
                shape = RoundedCornerShape(14.dp),
                colors = colors,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { Icon(painterResource(R.drawable.ic_backspace), stringResource(R.string.backspace), Modifier.size(28.dp)) }
            FilledTonalButton(
                onClick = onClear,
                shape = RoundedCornerShape(14.dp),
                colors = colors,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { FitText(stringResource(R.string.clear_amount), maxSize = 26.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

/** Los dos botones de cobro. Tocar uno guarda la venta. */
@Composable
fun PayButtons(enabled: Boolean, onCash: () -> Unit, onTransfer: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PayButton(stringResource(R.string.pay_cash), PayColors.cash, PayColors.onCash, enabled, onCash, Modifier.weight(1f).fillMaxHeight())
        PayButton(stringResource(R.string.pay_transfer), PayColors.transfer, PayColors.onTransfer, enabled, onTransfer, Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun PayButton(label: String, color: Color, onColor: Color, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = onColor,
            disabledContainerColor = color.copy(alpha = 0.3f),
            disabledContentColor = onColor.copy(alpha = 0.8f),
        ),
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 8.dp),
    ) { FitText(label, maxSize = 28.sp, fontWeight = FontWeight.Bold) }
}

/** Los productos que se cobran, siempre a la vista. Cada toque suma uno o pide los gramos. */
@Composable
fun ProductButtons(
    products: List<ProductWithPrice>,
    selectedId: Long?,
    draft: SaleDraft,
    onTap: (ProductWithPrice) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(170.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        items(products, key = { it.product.id }) { item ->
            val product = item.product
            val selected = product.id == selectedId
            val quantity = draft.quantityOfProduct(product.id)
            Surface(
                onClick = { onTap(item) },
                enabled = item.currentPrice != null,
                shape = MaterialTheme.shapes.medium,
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
            ) {
                Row(Modifier.heightIn(min = 68.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ProductPhoto(product.photo, product.name, Modifier.size(40.dp), CircleShape, 14.dp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        FitText(product.name, style = MaterialTheme.typography.titleMedium)
                        // Con algo cargado, la cantidad ocupa el lugar del precio: así el nombre no se achica.
                        if (quantity > 0) {
                            FitText(
                                "× " + formatQuantity(product.unitType, quantity),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            FitText(priceLabel(item), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

/** Tipos del producto elegido (opcional): dicen cuál se vendió, no cambian el precio. */
@Composable
fun TypeGrid(
    types: List<ProductType>,
    unitType: UnitType,
    draft: SaleDraft,
    onTap: (ProductType) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(120.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        items(types, key = { it.id }) { type ->
            val quantity = draft.quantityOfType(type.id)
            Surface(
                onClick = { onTap(type) },
                shape = MaterialTheme.shapes.medium,
                color = if (quantity > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column {
                    Box {
                        ProductPhoto(type.photo, type.name, Modifier.fillMaxWidth().aspectRatio(1.8f))
                        if (quantity > 0) {
                            Box(Modifier.align(Alignment.TopEnd).padding(4.dp)) { QuantityBadge(unitType, quantity) }
                        }
                    }
                    FitText(
                        type.name,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuantityBadge(unitType: UnitType, quantity: Long) {
    Badge(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
        Text(formatQuantity(unitType, quantity), fontSize = 15.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
    }
}

/** Líneas de la venta en curso. Tocar la cantidad la edita; la × del tipo lo saca para elegir otro. */
@Composable
fun DraftItems(
    items: List<DraftItem>,
    onQuantity: (DraftItem) -> Unit,
    onIncrement: (DraftItem) -> Unit,
    onDecrement: (DraftItem) -> Unit,
    onClearType: (DraftItem) -> Unit,
    onRemove: (DraftItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier, contentPadding = PaddingValues(start = 16.dp, end = 4.dp, bottom = 4.dp)) {
        items(items, key = { "${it.productId}-${it.typeId}" }) { item ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val type = item.typeName
                    Text(
                        item.name,
                        style = if (type == null) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (type != null) {
                        Row(
                            Modifier.clickable { onClearType(item) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                type,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                painterResource(R.drawable.ic_close),
                                stringResource(R.string.change_type),
                                Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                if (item.unitType == UnitType.UNIT) {
                    IconButton(onClick = { onDecrement(item) }) {
                        Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.subtract_one))
                    }
                }
                TextButton(onClick = { onQuantity(item) }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text(formatQuantity(item.unitType, item.quantity), style = MaterialTheme.typography.titleMedium)
                }
                if (item.unitType == UnitType.UNIT) {
                    IconButton(onClick = { onIncrement(item) }) {
                        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_one))
                    }
                }
                Text(formatPesos(item.total), Modifier.widthIn(min = 76.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.titleSmall)
                IconButton(onClick = { onRemove(item) }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.remove))
                }
            }
        }
    }
}

private val QUICK_GRAMS = listOf(125L to R.string.grams_eighth, 250L to R.string.grams_quarter, 500L to R.string.grams_half, 1000L to R.string.grams_kilo)
private val QUICK_UNITS = listOf(3L, 6L, 12L, 24L)

/** Cantidad de una línea: botones con las más comunes, o cualquier otra escrita. */
@Composable
fun QuantityDialog(item: DraftItem, onConfirm: (Long) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable(item.productId, item.typeId) { mutableStateOf(if (item.quantity > 0) item.quantity.toString() else "") }
    val quantity = text.toLongOrNull() ?: 0
    val byGrams = item.unitType == UnitType.GRAM
    val name = listOfNotNull(item.name, item.typeName).joinToString(" · ")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name) },
        text = {
            // Con scroll: si el teclado achica el diálogo, el campo sigue a la vista.
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(if (byGrams) R.string.per_kg else R.string.per_unit, formatPesos(item.unitPrice)) + "  ·  " +
                        stringResource(R.string.line_total, formatPesos(lineTotal(item.unitType, quantity, item.unitPrice))),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (byGrams) {
                        QUICK_GRAMS.forEach { (value, label) ->
                            QuickButton(stringResource(label), formatGrams(value), Modifier.weight(1f)) { onConfirm(value) }
                        }
                    } else {
                        QUICK_UNITS.forEach { value -> QuickButton("$value", null, Modifier.weight(1f)) { onConfirm(value) } }
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit).take(if (byGrams) 6 else 4) },
                    label = { Text(stringResource(if (byGrams) R.string.grams_label else R.string.units_label)) },
                    suffix = if (byGrams) { { Text("g") } } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (quantity > 0) onConfirm(quantity) }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(quantity) }, enabled = quantity > 0) { Text(stringResource(R.string.accept)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun QuickButton(label: String, detail: String?, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 10.dp),
        modifier = modifier,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FitText(label, fontWeight = FontWeight.SemiBold)
            if (detail != null) FitText(detail, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    FitText(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}
