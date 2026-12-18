package com.tomas.lanueva.ui.sale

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomas.lanueva.R
import com.tomas.lanueva.data.catalog.Category
import com.tomas.lanueva.data.catalog.ProductWithPrice
import com.tomas.lanueva.data.catalog.UnitType
import com.tomas.lanueva.data.sales.DraftItem
import com.tomas.lanueva.data.sales.SaleDraft
import com.tomas.lanueva.data.sales.lineTotal
import com.tomas.lanueva.ui.catalog.priceLabel
import com.tomas.lanueva.ui.components.ProductPhoto
import com.tomas.lanueva.ui.theme.PayColors
import com.tomas.lanueva.util.formatGrams
import com.tomas.lanueva.util.formatPesos

/** Monto grande, de dónde sale, y la diferencia con los productos si se escribió a mano. */
@Composable
fun AmountDisplay(draft: SaleDraft, onBackspace: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    formatPesos(draft.amount),
                    fontSize = 52.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    color = if (draft.amount == 0L) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                )
                val detail = when {
                    draft.difference != null -> stringResource(R.string.products_total, formatPesos(draft.itemsTotal)) +
                        " · " + stringResource(R.string.difference, formatPesos(draft.difference!!))
                    draft.items.isNotEmpty() && !draft.amountTyped -> stringResource(R.string.amount_from_products)
                    else -> " "
                }
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalIconButton(onClick = onBackspace, modifier = Modifier.size(64.dp)) {
                Icon(painterResource(R.drawable.ic_backspace), stringResource(R.string.backspace), Modifier.size(28.dp))
            }
        }
    }
}

private val KEY_ROWS = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("0", "00", "000"))

/** Teclado numérico con 00 y 000 (los precios van en miles) y C para volver al monto de los productos. */
@Composable
fun Keypad(onDigits: (String) -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(3f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            KEY_ROWS.forEach { row ->
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { key ->
                        FilledTonalButton(
                            onClick = { onDigits(key) },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) { Text(key, fontSize = 28.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
        FilledTonalButton(
            onClick = onClear,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            modifier = Modifier.weight(1f).fillMaxHeight(),
        ) { Text(stringResource(R.string.clear_amount), fontSize = 28.sp, fontWeight = FontWeight.SemiBold) }
    }
}

/** Los dos botones de cobro. Tocar uno guarda la venta. */
@Composable
fun PayButtons(enabled: Boolean, onCash: () -> Unit, onTransfer: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PayButton(stringResource(R.string.pay_cash), PayColors.cash, PayColors.onCash, enabled, onCash, Modifier.weight(1f))
        PayButton(stringResource(R.string.pay_transfer), PayColors.transfer, PayColors.onTransfer, enabled, onTransfer, Modifier.weight(1f))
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
        modifier = modifier.height(96.dp),
    ) { Text(label, fontSize = 30.sp, fontWeight = FontWeight.Bold) }
}

/** Fila de categorías con foto, para cambiar rápido entre "carpetas". */
@Composable
fun CategoryRow(categories: List<Category>, selectedId: Long?, onSelect: (Long) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
        items(categories, key = { it.id }) { category ->
            val selected = category.id == selectedId
            Surface(
                onClick = { onSelect(category.id) },
                shape = RoundedCornerShape(50),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            ) {
                Row(Modifier.padding(start = 6.dp, end = 18.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ProductPhoto(category.photo, category.name, Modifier.size(40.dp), CircleShape, 16.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(category.name, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
fun ProductGrid(
    products: List<ProductWithPrice>,
    draft: SaleDraft,
    onTap: (ProductWithPrice) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(128.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier,
    ) {
        items(products, key = { it.product.id }) { item ->
            val quantity = draft.quantityOf(item.product.id)
            val enabled = item.currentPrice != null
            Surface(
                onClick = { onTap(item) },
                enabled = enabled,
                shape = MaterialTheme.shapes.medium,
                color = if (quantity > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column {
                    Box {
                        ProductPhoto(item.product.photo, item.product.name, Modifier.fillMaxWidth().aspectRatio(1.25f), RoundedCornerShape(12.dp))
                        if (quantity > 0) {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                            ) {
                                Text(
                                    if (item.product.unitType == UnitType.GRAM) formatGrams(quantity) else "$quantity",
                                    fontSize = 15.sp,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                        Text(item.product.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(priceLabel(item), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Productos de la venta en curso, con + / − para corregir rápido. */
@Composable
fun DraftItems(
    items: List<DraftItem>,
    onEdit: (DraftItem) -> Unit,
    onDecrement: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) {
        Box(modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.sale_items_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(modifier, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
        items(items, key = { it.productId }) { item ->
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                ProductPhoto(item.photo, item.name, Modifier.size(36.dp), CircleShape, 14.dp)
                Spacer(Modifier.width(10.dp))
                Text(item.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (item.unitType == UnitType.UNIT) {
                    IconButton(onClick = { onDecrement(item.productId) }) {
                        Icon(painterResource(R.drawable.ic_remove), null)
                    }
                }
                TextButton(onClick = { onEdit(item) }) {
                    Text(
                        if (item.unitType == UnitType.GRAM) formatGrams(item.quantity) else "× ${item.quantity}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                if (item.unitType == UnitType.UNIT) {
                    IconButton(onClick = { onEdit(item) }) { Icon(painterResource(R.drawable.ic_add), null) }
                }
                Text(formatPesos(item.total), Modifier.width(96.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.titleSmall)
                IconButton(onClick = { onRemove(item.productId) }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.remove))
                }
            }
        }
    }
}

private val QUICK_GRAMS = listOf(125L to R.string.grams_eighth, 250L to R.string.grams_quarter, 500L to R.string.grams_half, 1000L to R.string.grams_kilo)

/** Cantidad en gramos: botones de octavo, cuarto, medio y kilo, o cualquier otra cantidad. */
@Composable
fun GramsDialog(item: DraftItem, onConfirm: (Long) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable(item.productId) { mutableStateOf(if (item.quantity > 0) item.quantity.toString() else "") }
    val grams = text.toLongOrNull() ?: 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.grams_title, item.name, formatPesos(item.unitPrice))) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QUICK_GRAMS.forEach { (value, label) ->
                        FilledTonalButton(
                            onClick = { onConfirm(value) },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(stringResource(label), fontWeight = FontWeight.SemiBold)
                                Text(formatGrams(value), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit).take(6) },
                    label = { Text(stringResource(R.string.grams_label)) },
                    suffix = { Text("g") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.grams_total, formatPesos(lineTotal(UnitType.GRAM, grams, item.unitPrice))),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(grams) }, enabled = grams > 0) { Text(stringResource(R.string.add)) }
        },
        dismissButton = {
            Row {
                if (item.quantity > 0) TextButton(onClick = { onConfirm(0) }) { Text(stringResource(R.string.remove)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

@Composable
fun FullScreenMessage(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) { content() }
}
