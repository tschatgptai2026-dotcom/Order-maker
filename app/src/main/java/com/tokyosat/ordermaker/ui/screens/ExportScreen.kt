package com.tokyosat.ordermaker.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokyosat.ordermaker.data.OrderRepository
import com.tokyosat.ordermaker.data.OrderWithItems
import com.tokyosat.ordermaker.ui.theme.CardBorder
import com.tokyosat.ordermaker.ui.theme.NavyPrimary
import com.tokyosat.ordermaker.ui.theme.SurfaceBg
import com.tokyosat.ordermaker.ui.theme.TextPrimary
import com.tokyosat.ordermaker.ui.theme.TextSecondary
import com.tokyosat.ordermaker.util.CalcUtils
import com.tokyosat.ordermaker.util.OrderCsvExporter
import com.tokyosat.ordermaker.util.ShareUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal

private enum class ExportRange(val label: String, val tag: String) {
    TODAY("Today", "today"),
    LAST_7("Last 7 Days", "7days"),
    LAST_30("Last 30 Days", "30days"),
    ALL("All Orders", "all")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(
    companyId: Long,
    repository: OrderRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val companies by repository.observeCompanies().collectAsState(initial = emptyList())
    val currentCompany = companies.firstOrNull { it.id == companyId }

    var selectedRange by remember { mutableStateOf(ExportRange.TODAY) }
    var includeBothCompanies by remember { mutableStateOf(false) }
    var previewOrders by remember { mutableStateOf<List<OrderWithItems>>(emptyList()) }

    LaunchedEffect(selectedRange, includeBothCompanies, companyId) {
        val now = System.currentTimeMillis()
        val (startMs, endMs) = when (selectedRange) {
            ExportRange.TODAY -> CalcUtils.startOfDay(now) to CalcUtils.endOfDay(now)
            ExportRange.LAST_7 -> CalcUtils.daysAgoStart(6) to CalcUtils.endOfDay(now)
            ExportRange.LAST_30 -> CalcUtils.daysAgoStart(29) to CalcUtils.endOfDay(now)
            ExportRange.ALL -> 0L to Long.MAX_VALUE
        }
        val filterCompany = if (includeBothCompanies) null else companyId
        previewOrders = repository.getOrdersInRange(filterCompany, startMs, endMs)
    }

    val totalAmount = remember(previewOrders) {
        previewOrders.fold(BigDecimal.ZERO) { acc, ow -> acc.add(CalcUtils.parseDecimal(ow.order.grandTotal)) }
    }
    val totalLines = remember(previewOrders) {
        previewOrders.sumOf { it.items.size }
    }

    Scaffold(
        containerColor = SurfaceBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NavyPrimary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("End-of-Day Export (CSV / Excel)", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("1. Choose Date Range", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportRange.entries.take(2).forEach { range ->
                            FilterChip(
                                selected = selectedRange == range,
                                onClick = { selectedRange = range },
                                label = { Text(range.label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportRange.entries.drop(2).forEach { range ->
                            FilterChip(
                                selected = selectedRange == range,
                                onClick = { selectedRange = range },
                                label = { Text(range.label) }
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text("2. Choose Company", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !includeBothCompanies,
                            onClick = { includeBothCompanies = false },
                            label = { Text(currentCompany?.nameEn?.take(18) ?: "Current Company") }
                        )
                        FilterChip(
                            selected = includeBothCompanies,
                            onClick = { includeBothCompanies = true },
                            label = { Text("Both Companies") }
                        )
                    }
                }
            }

            // Summary Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Export Preview", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Orders included:", color = TextSecondary)
                        Text("${previewOrders.size}", fontWeight = FontWeight.Bold, color = TextPrimary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Item rows:", color = TextSecondary)
                        Text("$totalLines", fontWeight = FontWeight.Bold, color = TextPrimary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Value (Incl. VAT):", color = TextSecondary)
                        Text(
                            "AED ${CalcUtils.formatMoneyDisplay(totalAmount)}",
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                    }
                }
            }

            Button(
                enabled = previewOrders.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                onClick = {
                    scope.launch {
                        try {
                            val companiesMap = companies.associateBy { it.id }
                            val tag = (if (includeBothCompanies) "all_companies" else currentCompany?.key ?: "company") +
                                "_${selectedRange.tag}"
                            val file = withContext(Dispatchers.IO) {
                                OrderCsvExporter.exportDetailedCsv(context, companiesMap, previewOrders, tag)
                            }
                            ShareUtils.shareCsv(context, file, "Share Daily Orders CSV")
                        } catch (e: Exception) {
                            Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Export & Share CSV (Excel / Tally)", fontWeight = FontWeight.Bold)
            }

            Text(
                text = "The exported CSV file opens cleanly in Microsoft Excel and Google Sheets (UTF-8 formatted) and includes every line item, FOC qty, VAT 5%, Invoice Type, and Car No.",
                fontSize = 12.sp,
                color = TextSecondary
            )
        }
    }
}
