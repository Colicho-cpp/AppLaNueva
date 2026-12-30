package com.tomas.lanueva.ui.cash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomas.lanueva.R
import com.tomas.lanueva.data.sales.CashSummary
import com.tomas.lanueva.data.sales.percentChange
import com.tomas.lanueva.ui.WIDE_WINDOW
import com.tomas.lanueva.ui.components.FitText
import com.tomas.lanueva.ui.theme.PayColors
import com.tomas.lanueva.ui.windowWidth
import com.tomas.lanueva.util.formatDateLong
import com.tomas.lanueva.util.formatDateShort
import com.tomas.lanueva.util.formatPercent
import com.tomas.lanueva.util.formatPesos

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashSummaryScreen(
    sessionId: Long,
    onBack: () -> Unit,
    onOpenSales: (Long) -> Unit,
    viewModel: CashSummaryViewModel = hiltViewModel(
        key = "summary-$sessionId",
        creationCallback = { factory: CashSummaryViewModel.Factory -> factory.create(sessionId) },
    ),
) {
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    FitText(summary?.let { formatDateLong(it.session.date) } ?: stringResource(R.string.summary_title))
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back)) }
                },
                actions = {
                    TextButton(onClick = { onOpenSales(sessionId) }) { Text(stringResource(R.string.see_sales)) }
                },
            )
        },
    ) { padding ->
        val current = summary ?: return@Scaffold
        Box(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            SummaryContent(current, Modifier.widthIn(max = 960.dp).padding(16.dp))
        }
    }
}

@Composable
private fun SummaryContent(summary: CashSummary, modifier: Modifier) {
    val stats = summary.stats
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        StatCard(stringResource(R.string.total_day), formatPesos(stats.total), big = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            StatCard(stringResource(R.string.total_cash), formatPesos(stats.cash), accent = PayColors.cash, modifier = Modifier.weight(1f))
            StatCard(
                stringResource(R.string.total_transfer),
                formatPesos(stats.transfer),
                accent = PayColors.transfer,
                detail = stringResource(R.string.transfers_checked, stats.transfersChecked, stats.transferCount),
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ComparisonCard(
                stringResource(R.string.vs_previous),
                stats.total,
                summary.previousTotal,
                summary.previous?.let { formatDateShort(it.date) },
                Modifier.weight(1f),
            )
            ComparisonCard(
                stringResource(R.string.vs_last_week),
                stats.total,
                summary.lastWeekTotal,
                summary.lastWeekTotal?.let { formatDateShort(summary.session.date.minusWeeks(1)) },
                Modifier.weight(1f),
            )
        }
        FlowRow(
            maxItemsInEachRow = if (windowWidth() >= WIDE_WINDOW) 4 else 2,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StatCard(
                stringResource(R.string.sales_count),
                stats.salesCount.toString(),
                detail = if (stats.annulledCount > 0) stringResource(R.string.annulled_count, stats.annulledCount) else null,
                modifier = Modifier.weight(1f),
            )
            StatCard(stringResource(R.string.average_ticket), formatPesos(stats.averageTicket), modifier = Modifier.weight(1f))
            StatCard(stringResource(R.string.morning), formatPesos(stats.morning), modifier = Modifier.weight(1f))
            StatCard(stringResource(R.string.afternoon), formatPesos(stats.afternoon), modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    big: Boolean = false,
    accent: Color = Color.Unspecified,
    detail: String? = null,
) {
    Surface(modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = if (big) 52.sp else 28.sp),
                maxLines = 1,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ComparisonCard(label: String, current: Long, other: Long?, otherDate: String?, modifier: Modifier) {
    val change = percentChange(current, other)
    val color = when {
        change == null -> Color.Unspecified
        change >= 0 -> Color(0xFF2E7D32)
        else -> MaterialTheme.colorScheme.error
    }
    StatCard(
        label = label,
        value = change?.let(::formatPercent) ?: "—",
        accent = color,
        detail = if (other != null && otherDate != null) stringResource(R.string.comparison_detail, otherDate, formatPesos(other))
        else stringResource(R.string.no_comparison),
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashHistoryScreen(
    onBack: () -> Unit,
    onOpenSession: (Long) -> Unit,
    viewModel: CashHistoryViewModel = hiltViewModel(),
) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.cash_history)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back)) }
                },
            )
        },
    ) { padding ->
        val list = rows ?: return@Scaffold
        if (list.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.history_empty))
            }
            return@Scaffold
        }
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(list, key = { it.session.id }) { row ->
                Surface(
                    onClick = { onOpenSession(row.session.id) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(formatDateLong(row.session.date), style = MaterialTheme.typography.titleMedium)
                            val detail = pluralStringResource(R.plurals.history_row_detail, row.count, row.count) +
                                if (row.session.closedAt == null) " · " + stringResource(R.string.still_open) else ""
                            Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(formatPesos(row.total), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
