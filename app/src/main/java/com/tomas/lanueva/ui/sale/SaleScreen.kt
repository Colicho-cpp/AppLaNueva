package com.tomas.lanueva.ui.sale

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomas.lanueva.R
import com.tomas.lanueva.data.sales.PaymentMethod
import com.tomas.lanueva.util.formatDateLong
import com.tomas.lanueva.util.formatPesos
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaleScreen(
    onOpenDaySales: (sessionId: Long) -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenHistory: () -> Unit,
    onCashClosed: (sessionId: Long) -> Unit,
    viewModel: SaleViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) viewModel.exportBackup(uri)
    }

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collect { event ->
            // Cada aviso reemplaza al anterior: con ventas seguidas no se acumulan.
            snackbar.currentSnackbarData?.dismiss()
            when (event) {
                is SaleEvent.Saved -> scope.launch {
                    val method = resources.getString(
                        if (event.method == PaymentMethod.CASH) R.string.pay_cash else R.string.pay_transfer,
                    )
                    val result = snackbar.showSnackbar(
                        message = resources.getString(R.string.sale_saved, formatPesos(event.amount), method),
                        actionLabel = resources.getString(R.string.undo),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undo(event.saleId)
                }
                SaleEvent.Undone -> scope.launch { snackbar.showSnackbar(resources.getString(R.string.sale_undone)) }
                is SaleEvent.CashClosed -> onCashClosed(event.sessionId)
                is SaleEvent.Backup -> scope.launch {
                    snackbar.showSnackbar(resources.getString(if (event.ok) R.string.backup_done else R.string.backup_failed))
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val session = state.session
                    Text(
                        if (session == null) stringResource(R.string.app_name)
                        else stringResource(R.string.cash_open_since, formatDateLong(session.date)),
                    )
                },
                actions = {
                    val session = state.session
                    if (session != null) {
                        TextButton(onClick = { onOpenDaySales(session.id) }) {
                            Icon(painterResource(R.drawable.ic_list), null, Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.day_sales))
                        }
                    }
                    TextButton(onClick = onOpenCatalog) {
                        Icon(painterResource(R.drawable.ic_folder), null, Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.catalog))
                    }
                    if (session != null) {
                        OutlinedButton(onClick = viewModel::askClose, modifier = Modifier.padding(horizontal = 4.dp)) {
                            Icon(painterResource(R.drawable.ic_lock), null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.close_cash))
                        }
                    }
                    var menu by rememberSaveable { mutableStateOf(false) }
                    IconButton(onClick = { menu = true }) {
                        Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.more))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.cash_history)) },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_history), null) },
                            onClick = { menu = false; onOpenHistory() },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.export_backup)) },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_download), null) },
                            onClick = {
                                menu = false
                                backupLauncher.launch("lanueva-respaldo-${LocalDate.now()}.zip")
                            },
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val modifier = Modifier.padding(padding).fillMaxSize()
        when {
            state.loading -> Unit
            state.session == null -> CashClosed(onOpen = viewModel::openCash, modifier = modifier)
            else -> Column(modifier) {
                if (state.sessionIsStale) StaleBanner(state.session!!.date, onClose = viewModel::askClose)
                SaleLayout(state, viewModel, onOpenCatalog)
            }
        }
    }

    state.gramsFor?.let { item ->
        GramsDialog(item = item, onConfirm = viewModel::setGrams, onDismiss = viewModel::dismissGrams)
    }
    if (state.confirmClose) {
        AlertDialog(
            onDismissRequest = viewModel::cancelClose,
            title = { Text(stringResource(R.string.close_cash_confirm_title)) },
            text = { Text(stringResource(R.string.close_cash_confirm_body)) },
            confirmButton = { TextButton(onClick = viewModel::closeCash) { Text(stringResource(R.string.close_cash)) } },
            dismissButton = { TextButton(onClick = viewModel::cancelClose) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/**
 * En horizontal: monto, teclado y cobro a la izquierda; productos a la derecha. En vertical
 * (Android 16 puede ignorar la orientación en tablets) los productos van arriba.
 */
@Composable
private fun SaleLayout(state: SaleUiState, viewModel: SaleViewModel, onOpenCatalog: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        val halfHeight = maxHeight * 0.5f
        val amountPanel = @Composable { mod: Modifier ->
            Column(mod, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AmountDisplay(state.draft, onBackspace = viewModel::backspace, modifier = Modifier.fillMaxWidth())
                Keypad(onDigits = viewModel::digits, onClear = viewModel::clearAmount, modifier = Modifier.weight(1f).fillMaxWidth())
                PayButtons(
                    enabled = state.draft.canPay,
                    onCash = { viewModel.pay(PaymentMethod.CASH) },
                    onTransfer = { viewModel.pay(PaymentMethod.TRANSFER) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        val productsPanel = @Composable { mod: Modifier, itemsHeight: Modifier ->
            Column(mod) {
                if (state.categories.isEmpty()) {
                    NoProducts(onOpenCatalog, Modifier.weight(1f))
                } else {
                    Spacer(Modifier.height(8.dp))
                    CategoryRow(state.categories, state.selectedCategoryId, viewModel::selectCategory)
                    ProductGrid(state.products, state.draft, viewModel::tapProduct, Modifier.weight(1f))
                }
                HorizontalDivider()
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle(stringResource(R.string.sale_items_title), Modifier.weight(1f))
                    TextButton(onClick = viewModel::clearSale, enabled = !state.draft.isEmpty) {
                        Text(stringResource(R.string.clear_sale))
                    }
                }
                DraftItems(
                    items = state.draft.items,
                    onEdit = viewModel::editItem,
                    onDecrement = viewModel::decrement,
                    onRemove = viewModel::removeItem,
                    modifier = itemsHeight,
                )
            }
        }
        if (landscape) {
            Row(Modifier.fillMaxSize()) {
                amountPanel(Modifier.weight(0.42f).fillMaxHeight().padding(16.dp))
                VerticalDivider()
                productsPanel(Modifier.weight(0.58f).fillMaxHeight(), Modifier.heightIn(max = 220.dp))
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                productsPanel(Modifier.weight(1f).fillMaxWidth(), Modifier.heightIn(max = 160.dp))
                HorizontalDivider()
                amountPanel(Modifier.height(halfHeight).fillMaxWidth().padding(16.dp))
            }
        }
    }
}

@Composable
private fun CashClosed(onOpen: () -> Unit, modifier: Modifier) {
    Column(modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(painterResource(R.drawable.ic_lock), null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.cash_closed_title), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.cash_closed_body), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(32.dp))
        Button(onClick = onOpen, modifier = Modifier.height(80.dp).width(320.dp)) {
            Text(stringResource(R.string.open_cash), style = MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
private fun StaleBanner(date: LocalDate, onClose: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.stale_session, formatDateLong(date)),
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onClose) { Text(stringResource(R.string.close_cash)) }
        }
    }
}

@Composable
private fun NoProducts(onOpenCatalog: () -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(stringResource(R.string.no_categories), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = onOpenCatalog) { Text(stringResource(R.string.go_to_catalog)) }
    }
}
