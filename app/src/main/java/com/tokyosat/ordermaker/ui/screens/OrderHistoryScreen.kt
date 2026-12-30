package com.tokyosat.ordermaker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokyosat.ordermaker.data.CompanyIds
import com.tokyosat.ordermaker.data.InvoiceType
import com.tokyosat.ordermaker.data.OrderRepository
import com.tokyosat.ordermaker.data.OrderWithItems
import com.tokyosat.ordermaker.ui.components.CarNoChip
import com.tokyosat.ordermaker.ui.components.InvoiceTypeBadge
import com.tokyosat.ordermaker.ui.theme.CardBorder
import com.tokyosat.ordermaker.ui.theme.DangerRed
import com.tokyosat.ordermaker.ui.theme.NavyPrimary
import com.tokyosat.ordermaker.ui.theme.SurfaceBg
import com.tokyosat.ordermaker.ui.theme.TextPrimary
import com.tokyosat.ordermaker.ui.theme.TextSecondary
import com.tokyosat.ordermaker.util.CalcUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderHistoryScreen(
    companyId: Long,
    repository: OrderRepository,
    onBack: () -> Unit,
    onPreviewOrder: (Long) -> Unit,
    onEditOrder: (Long) -> Unit,
    onDuplicateOrder: (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    val company by repository.observeCompany(companyId).collectAsState(initial = null)
    val orders by repository.observeOrders(companyId).collectAsState(initial = emptyList())

    var searchQuery by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf<InvoiceType?>(null) }
    var pendingDelete by remember { mutableStateOf<OrderWithItems?>(null) }

    val filtered = remember(orders, searchQuery, filterType) {
        val q = searchQuery.trim()
        orders.filter { ow ->
            val o = ow.order
            val matchesType = filterType == null || InvoiceType.fromString(o.invoiceType) == filterType
            val matchesQuery = q.isEmpty() ||
                o.orderNumber.contains(q, ignoreCase = true) ||
                o.customerCode.contains(q, ignoreCase = true) ||
                o.customerName.contains(q, ignoreCase = true) ||
                o.carNo.contains(q, ignoreCase = true)
            matchesType && matchesQuery
        }
    }

    pendingDelete?.let { ow ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Order?") },
            text = { Text("Permanently delete order ${ow.order.orderNumber}?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                    onClick = {
                        scope.launch {
                            repository.deleteOrder(ow.order.id)
                            pendingDelete = null
                        }
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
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
                title = {
                    Column {
                        Text("Order History (${orders.size})", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(company?.nameEn ?: "", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search order no, customer, car no...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = filterType == null,
                    onClick = { filterType = null },
                    label = { Text("ALL") }
                )
                InvoiceType.entries.forEach { type ->
                    FilterChip(
                        selected = filterType == type,
                        onClick = { filterType = if (filterType == type) null else type },
                        label = { Text(type.label) }
                    )
                }
            }

            if (filtered.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (orders.isEmpty()) "No orders saved yet" else "No orders match your filter",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filtered, key = { it.order.id }) { ow ->
                        val o = ow.order
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPreviewOrder(o.id) },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, CardBorder)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(o.orderNumber, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        Spacer(Modifier.width(8.dp))
                                        InvoiceTypeBadge(InvoiceType.fromString(o.invoiceType))
                                        if (o.carNo.isNotBlank()) {
                                            Spacer(Modifier.width(6.dp))
                                            CarNoChip(o.carNo)
                                        }
                                    }
                                    Text(
                                        text = "AED ${CalcUtils.formatMoneyDisplay(o.grandTotal)}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = NavyPrimary
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "${o.customerCode} — ${o.customerName}".trim(' ', '—'),
                                    fontSize = 14.sp,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                                val qtySummary = if (o.companyId == CompanyIds.MAHABUB_PERFUMES) {
                                    val tot = CalcUtils.formatQty(
                                        CalcUtils.parseDecimal(o.totalSaleQty).add(CalcUtils.parseDecimal(o.totalFocQty))
                                    )
                                    "Sale: ${CalcUtils.formatQty(o.totalSaleQty)} / FOC: ${CalcUtils.formatQty(o.totalFocQty)} / Total: $tot"
                                } else {
                                    "Sale Qty: ${CalcUtils.formatQty(o.totalSaleQty)}"
                                }
                                Text(
                                    text = "${CalcUtils.formatDateTime(o.orderTimestamp)} • ${ow.items.size} items • $qtySummary",
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                                HorizontalDivider(color = CardBorder, modifier = Modifier.padding(vertical = 8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    TextButton(onClick = { onPreviewOrder(o.id) }) {
                                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("PDF", fontSize = 12.sp)
                                    }
                                    TextButton(onClick = { onEditOrder(o.id) }) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit", fontSize = 12.sp)
                                    }
                                    TextButton(onClick = { onDuplicateOrder(o.id) }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Copy", fontSize = 12.sp)
                                    }
                                    TextButton(onClick = { pendingDelete = ow }) {
                                        Icon(Icons.Default.Delete, contentDescription = null, tint = DangerRed, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Delete", fontSize = 12.sp, color = DangerRed)
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}
