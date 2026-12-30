package com.tomas.lanueva.ui.sale

import androidx.annotation.DrawableRes
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomas.lanueva.R
import com.tomas.lanueva.data.sales.CashSession
import com.tomas.lanueva.data.sales.PaymentMethod
import com.tomas.lanueva.ui.NARROW_WINDOW
import com.tomas.lanueva.ui.WIDE_WINDOW
import com.tomas.lanueva.ui.components.FitText
import com.tomas.lanueva.ui.windowWidth
import com.tomas.lanueva.util.formatDateLong
import com.tomas.lanueva.util.formatDateShort
import com.tomas.lanueva.util.formatPesos
import kotlinx.coroutines.launch
import java.time.LocalDate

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
            SaleTopBar(
                session = state.session,
                onOpenDaySales = onOpenDaySales,
                onOpenCatalog = onOpenCatalog,
                onOpenHistory = onOpenHistory,
                onCloseCash = viewModel::askClose,
                onExport = { backupLauncher.launch("lanueva-respaldo-${LocalDate.now()}.zip") },
            )
        },
        // Con la caja abierta, los avisos van sobre los productos: abajo taparían los botones de cobro.
        snackbarHost = { if (state.session == null) SnackbarHost(snackbar) },
    ) { padding ->
        val modifier = Modifier.padding(padding).fillMaxSize()
        when {
            state.loading -> Unit
            state.session == null -> CashClosed(onOpen = viewModel::openCash, modifier = modifier)
            else -> Column(modifier) {
                if (state.sessionIsStale) StaleBanner(state.session!!.date, onClose = viewModel::askClose)
                SaleLayout(state, viewModel, onOpenCatalog, snackbar)
            }
        }
    }

    state.quantityFor?.let { item ->
        QuantityDialog(item = item, onConfirm = viewModel::setQuantity, onDismiss = viewModel::dismissQuantity)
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
 * En horizontal: monto, teclado y cobro a la izquierda; productos a la derecha. En vertical los
 * productos van arriba. El teclado y los botones reparten el alto disponible.
 */
@Composable
private fun SaleLayout(state: SaleUiState, viewModel: SaleViewModel, onOpenCatalog: () -> Unit, snackbar: SnackbarHostState) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) {
            val itemsMax = maxHeight * 0.32f
            Row(Modifier.fillMaxSize()) {
                AmountPanel(state, viewModel, Modifier.weight(0.42f).fillMaxHeight())
                VerticalDivider()
                Box(Modifier.weight(0.58f).fillMaxHeight()) {
                    ProductsPanel(state, viewModel, onOpenCatalog, itemsMax, Modifier.fillMaxSize())
                    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
                }
            }
        } else {
            val itemsMax = maxHeight * 0.17f
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(0.5f).fillMaxWidth()) {
                    ProductsPanel(state, viewModel, onOpenCatalog, itemsMax, Modifier.fillMaxSize())
                    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
                }
                HorizontalDivider()
                AmountPanel(state, viewModel, Modifier.weight(0.5f).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun AmountPanel(state: SaleUiState, viewModel: SaleViewModel, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val compact = maxHeight < 380.dp
        val gap = if (compact) 6.dp else 10.dp
        val payHeight = (maxHeight * 0.17f).coerceIn(48.dp, 96.dp)
        Column(Modifier.fillMaxSize().padding(if (compact) 8.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(gap)) {
            AmountDisplay(state.draft, modifier = Modifier.fillMaxWidth(), compact = compact)
            Keypad(
                onDigits = viewModel::digits,
                onBackspace = viewModel::backspace,
                onClear = viewModel::clearAmount,
                gap = gap,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            PayButtons(
                enabled = state.draft.canPay,
                onCash = { viewModel.pay(PaymentMethod.CASH) },
                onTransfer = { viewModel.pay(PaymentMethod.TRANSFER) },
                modifier = Modifier.fillMaxWidth().height(payHeight),
            )
        }
    }
}

/** Productos, tipos del producto elegido y líneas de la venta en curso. */
@Composable
private fun ProductsPanel(
    state: SaleUiState,
    viewModel: SaleViewModel,
    onOpenCatalog: () -> Unit,
    itemsMaxHeight: Dp,
    modifier: Modifier,
) {
    Column(modifier) {
        val selected = state.selected
        when {
            state.products.isEmpty() -> NoProducts(onOpenCatalog, Modifier.weight(1f))
            selected == null || state.types.isEmpty() ->
                ProductButtons(state.products, selected?.product?.id, state.draft, viewModel::tapProduct, Modifier.weight(1f))
            else -> {
                ProductButtons(
                    state.products,
                    selected.product.id,
                    state.draft,
                    viewModel::tapProduct,
                    Modifier.weight(1f, fill = false),
                )
                SectionTitle(
                    stringResource(R.string.types_of, selected.product.name),
                    Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                )
                TypeGrid(state.types, selected.product.unitType, state.draft, viewModel::tapType, Modifier.weight(1.3f))
            }
        }
        if (state.draft.items.isNotEmpty()) {
            HorizontalDivider()
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle(stringResource(R.string.sale_items_title), Modifier.weight(1f))
                TextButton(
                    onClick = viewModel::clearSale,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.height(36.dp),
                ) { Text(stringResource(R.string.clear_sale)) }
            }
            DraftItems(
                items = state.draft.items,
                onQuantity = viewModel::askQuantity,
                onIncrement = viewModel::increment,
                onDecrement = viewModel::decrement,
                onClearType = viewModel::clearType,
                onRemove = viewModel::removeItem,
                modifier = Modifier.heightIn(max = itemsMaxHeight),
            )
        }
    }
}

@Composable
private fun CashClosed(onOpen: () -> Unit, modifier: Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(painterResource(R.drawable.ic_lock), null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.cash_closed_title), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.cash_closed_body), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(32.dp))
        Button(onClick = onOpen, modifier = Modifier.height(80.dp).widthIn(max = 320.dp).fillMaxWidth()) {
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
        Text(stringResource(R.string.no_products), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = onOpenCatalog) { Text(stringResource(R.string.go_to_catalog)) }
    }
}

/**
 * Barra superior según el ancho: ícono y texto en pantallas anchas, solo texto en la tablet
 * vertical y solo íconos en un teléfono (con "Cerrar caja" dentro del menú).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaleTopBar(
    session: CashSession?,
    onOpenDaySales: (Long) -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenHistory: () -> Unit,
    onCloseCash: () -> Unit,
    onExport: () -> Unit,
) {
    val width = windowWidth()
    val wide = width >= WIDE_WINDOW
    val narrow = width < NARROW_WINDOW
    TopAppBar(
        title = {
            FitText(
                when {
                    session == null -> stringResource(R.string.app_name)
                    wide -> stringResource(R.string.cash_open_since, formatDateLong(session.date))
                    else -> formatDateShort(session.date)
                },
                style = if (wide) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            )
        },
        actions = {
            if (session != null) {
                BarAction(R.drawable.ic_list, stringResource(if (wide) R.string.day_sales else R.string.sales_count), wide, narrow) { onOpenDaySales(session.id) }
            }
            BarAction(R.drawable.ic_folder, stringResource(R.string.catalog), wide, narrow, onOpenCatalog)
            if (session != null && !narrow) {
                BarAction(R.drawable.ic_lock, stringResource(R.string.close_cash), wide, false, onCloseCash)
            }
            var menu by rememberSaveable { mutableStateOf(false) }
            IconButton(onClick = { menu = true }) {
                Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.more))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (session != null && narrow) {
                    MenuAction(R.drawable.ic_lock, stringResource(R.string.close_cash)) { menu = false; onCloseCash() }
                }
                MenuAction(R.drawable.ic_history, stringResource(R.string.cash_history)) { menu = false; onOpenHistory() }
                MenuAction(R.drawable.ic_download, stringResource(R.string.export_backup)) { menu = false; onExport() }
            }
        },
    )
}

@Composable
private fun BarAction(@DrawableRes icon: Int, label: String, wide: Boolean, iconOnly: Boolean, onClick: () -> Unit) {
    if (iconOnly) {
        IconButton(onClick = onClick) { Icon(painterResource(icon), label) }
        return
    }
    TextButton(onClick = onClick) {
        if (wide) {
            Icon(painterResource(icon), null, Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, maxLines = 1)
    }
}

@Composable
private fun MenuAction(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, leadingIcon = { Icon(painterResource(icon), null) }, onClick = onClick)
}
