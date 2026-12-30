package com.tomas.lanueva.ui.cash

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomas.lanueva.R
import com.tomas.lanueva.data.sales.CashStats
import com.tomas.lanueva.data.sales.PaymentMethod
import com.tomas.lanueva.data.sales.SaleWithItems
import com.tomas.lanueva.ui.theme.PayColors
import com.tomas.lanueva.util.formatPesos
import com.tomas.lanueva.util.formatQuantity
import com.tomas.lanueva.util.formatTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaySalesScreen(
    sessionId: Long,
    onBack: () -> Unit,
    viewModel: DaySalesViewModel = hiltViewModel(
        key = "day-sales-$sessionId",
        creationCallback = { factory: DaySalesViewModel.Factory -> factory.create(sessionId) },
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.day_sales)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back)) }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            state.stats?.let { TotalsBar(it) }
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val filters = listOf(
                    SalesFilter.ALL to R.string.filter_all,
                    SalesFilter.TRANSFERS to R.string.filter_transfers,
                    SalesFilter.UNCHECKED to R.string.filter_unchecked,
                )
                filters.forEach { (filter, label) ->
                    FilterChip(
                        selected = state.filter == filter,
                        onClick = { viewModel.setFilter(filter) },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
            if (state.sales.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(stringResource(R.string.sales_empty)) }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(state.sales, key = { it.sale.id }) { sale ->
                        SaleRow(sale, onClick = { viewModel.edit(sale) }, onToggleChecked = { viewModel.toggleChecked(sale) })
                    }
                }
            }
        }
    }
    state.editing?.let { sale ->
        EditSaleDialog(
            sale = sale,
            onSave = viewModel::saveCorrection,
            onToggleAnnulled = viewModel::toggleAnnulled,
            onDismiss = viewModel::dismissEdit,
        )
    }
}

@Composable
private fun TotalsBar(stats: CashStats) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        // Si no entran todos en un renglón, siguen en el de abajo.
        FlowRow(
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Total(stringResource(R.string.total_day), formatPesos(stats.total))
            Total(stringResource(R.string.total_cash), formatPesos(stats.cash), PayColors.cash)
            Total(stringResource(R.string.total_transfer), formatPesos(stats.transfer), PayColors.transfer)
            Total(stringResource(R.string.sales_count), stats.salesCount.toString())
            Total(stringResource(R.string.filter_transfers), stringResource(R.string.transfers_checked, stats.transfersChecked, stats.transferCount))
        }
    }
}

@Composable
private fun Total(label: String, value: String, color: Color = Color.Unspecified) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun SaleRow(sale: SaleWithItems, onClick: () -> Unit, onToggleChecked: () -> Unit) {
    val s = sale.sale
    val annulled = s.annulledAt != null
    val isTransfer = s.paymentMethod == PaymentMethod.TRANSFER
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(formatTime(s.createdAt), style = MaterialTheme.typography.titleMedium)
                    MethodBadge(s.paymentMethod)
                    val tags = listOfNotNull(
                        if (annulled) stringResource(R.string.annulled) else null,
                        if (s.editedAt != null) stringResource(R.string.edited) else null,
                    )
                    if (tags.isNotEmpty()) {
                        Text(tags.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                    }
                }
                Text(
                    itemsSummary(sale),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                formatPesos(s.amount),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textDecoration = if (annulled) TextDecoration.LineThrough else null,
            )
            // Tilde del control de transferencias: solo en las MP, opcional.
            Box(Modifier.width(56.dp), contentAlignment = Alignment.Center) {
                if (isTransfer && !annulled) {
                    Checkbox(checked = s.transferChecked, onCheckedChange = { onToggleChecked() })
                }
            }
        }
    }
}

@Composable
private fun MethodBadge(method: PaymentMethod) {
    val (color, label) = when (method) {
        PaymentMethod.CASH -> PayColors.cash to R.string.pay_cash
        PaymentMethod.TRANSFER -> PayColors.transfer to R.string.pay_transfer
    }
    Surface(color = color, contentColor = Color.White, shape = RoundedCornerShape(8.dp)) {
        Text(stringResource(label), Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun itemsSummary(sale: SaleWithItems): String {
    if (sale.items.isEmpty()) return stringResource(R.string.without_detail)
    return sale.items.joinToString(", ") {
        listOfNotNull(formatQuantity(it.unitType, it.quantity), it.productName, it.typeName?.let { type -> "($type)" }).joinToString(" ")
    }
}

@Composable
private fun EditSaleDialog(
    sale: SaleWithItems,
    onSave: (Long, PaymentMethod) -> Unit,
    onToggleAnnulled: () -> Unit,
    onDismiss: () -> Unit,
) {
    var amount by rememberSaveable(sale.sale.id) { mutableStateOf(sale.sale.amount.toString()) }
    var method by rememberSaveable(sale.sale.id) { mutableStateOf(sale.sale.paymentMethod) }
    val value = amount.toLongOrNull()?.takeIf { it > 0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_sale) + " · " + formatTime(sale.sale.createdAt)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(itemsSummary(sale))
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter(Char::isDigit).take(9) },
                    label = { Text(stringResource(R.string.amount)) },
                    prefix = { Text("$ ") },
                    isError = value == null,
                    supportingText = if (value == null) {
                        { Text(stringResource(R.string.invalid_amount)) }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    val options = listOf(PaymentMethod.CASH to R.string.pay_cash, PaymentMethod.TRANSFER to R.string.pay_transfer_long)
                    options.forEachIndexed { index, (option, label) ->
                        SegmentedButton(
                            selected = method == option,
                            onClick = { method = option },
                            shape = SegmentedButtonDefaults.itemShape(index, options.size),
                        ) { Text(stringResource(label)) }
                    }
                }
                TextButton(onClick = onToggleAnnulled) {
                    Icon(painterResource(R.drawable.ic_delete), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (sale.sale.annulledAt == null) R.string.annul_sale else R.string.restore_sale))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { value?.let { onSave(it, method) } }, enabled = value != null) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
