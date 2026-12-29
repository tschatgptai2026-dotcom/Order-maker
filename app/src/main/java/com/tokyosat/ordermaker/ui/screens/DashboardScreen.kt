package com.tokyosat.ordermaker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokyosat.ordermaker.data.InvoiceType
import com.tokyosat.ordermaker.data.OrderRepository
import com.tokyosat.ordermaker.data.PrefsManager
import com.tokyosat.ordermaker.ui.components.CarNoChip
import com.tokyosat.ordermaker.ui.components.CompanyLogo
import com.tokyosat.ordermaker.ui.components.InvoiceTypeBadge
import com.tokyosat.ordermaker.ui.components.PinPromptDialog
import com.tokyosat.ordermaker.ui.theme.CardBorder
import com.tokyosat.ordermaker.ui.theme.GoldAccent
import com.tokyosat.ordermaker.ui.theme.NavyLight
import com.tokyosat.ordermaker.ui.theme.NavyPrimary
import com.tokyosat.ordermaker.ui.theme.SurfaceBg
import com.tokyosat.ordermaker.ui.theme.TextPrimary
import com.tokyosat.ordermaker.ui.theme.TextSecondary
import com.tokyosat.ordermaker.util.CalcUtils
import java.math.BigDecimal

private enum class ProtectedTarget { ITEM_MASTER, SETTINGS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    companyId: Long,
    repository: OrderRepository,
    prefs: PrefsManager,
    onSwitchCompany: () -> Unit,
    onNewOrder: () -> Unit,
    onItemMaster: () -> Unit,
    onOrderHistory: () -> Unit,
    onExport: () -> Unit,
    onSettings: () -> Unit,
    onOpenOrder: (Long) -> Unit
) {
    val company by repository.observeCompany(companyId).collectAsState(initial = null)
    val itemCount by repository.observeItemCount(companyId).collectAsState(initial = 0)
    val allOrders by repository.observeOrders(companyId).collectAsState(initial = emptyList())
    val settings by prefs.settings.collectAsState()

    val now = remember { System.currentTimeMillis() }
    val todayStart = remember(now) { CalcUtils.startOfDay(now) }
    val todayEnd = remember(now) { CalcUtils.endOfDay(now) }
    val todayOrders by repository.observeOrdersInRange(companyId, todayStart, todayEnd)
        .collectAsState(initial = emptyList())

    val todayTotal = remember(todayOrders) {
        todayOrders.fold(BigDecimal.ZERO) { acc, o -> acc.add(CalcUtils.parseDecimal(o.grandTotal)) }
    }

    var pinTarget by remember { mutableStateOf<ProtectedTarget?>(null) }

    pinTarget?.let { target ->
        PinPromptDialog(
            title = "Manager PIN Required",
            subtitle = if (target == ProtectedTarget.ITEM_MASTER) {
                "Enter Manager PIN to open Item List."
            } else {
                "Enter Manager PIN to open Settings."
            },
            onVerify = { prefs.verifyPin(it) },
            onSuccess = {
                pinTarget = null
                when (target) {
                    ProtectedTarget.ITEM_MASTER -> onItemMaster()
                    ProtectedTarget.SETTINGS -> onSettings()
                }
            },
            onDismiss = { pinTarget = null }
        )
    }

    Scaffold(
        containerColor = SurfaceBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NavyPrimary,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CompanyLogo(companyId = companyId, size = 34.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = company?.nameEn ?: "Loading...",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = "Car No: ${settings.carNo.ifBlank { "Not set" }}",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onSwitchCompany) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = "Switch Company")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Today summary card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("TODAY'S ORDERS", fontSize = 11.sp, color = TextSecondary, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${todayOrders.size}",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("TODAY'S TOTAL (INCL. VAT)", fontSize = 11.sp, color = TextSecondary, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "AED ${CalcUtils.formatMoneyDisplay(todayTotal)}",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }
                }
            }

            // Primary CTA: New Order
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onNewOrder),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.AddCircle,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Create New Order",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Credit / Cash / Advance • Auto 5% VAT & PDF",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Action Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DashboardTile(
                    icon = Icons.Default.Inventory2,
                    title = "Item List",
                    subtitle = "$itemCount items",
                    locked = settings.isPinEnabled,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (settings.isPinEnabled) pinTarget = ProtectedTarget.ITEM_MASTER
                        else onItemMaster()
                    }
                )
                DashboardTile(
                    icon = Icons.Default.History,
                    title = "Order History",
                    subtitle = "${allOrders.size} saved",
                    locked = false,
                    modifier = Modifier.weight(1f),
                    onClick = onOrderHistory
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DashboardTile(
                    icon = Icons.Default.Download,
                    title = "Export CSV",
                    subtitle = "End-of-day sheet",
                    locked = false,
                    modifier = Modifier.weight(1f),
                    onClick = onExport
                )
                DashboardTile(
                    icon = Icons.Default.Settings,
                    title = "Settings",
                    subtitle = "Car No, PIN, Backup",
                    locked = settings.isPinEnabled,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (settings.isPinEnabled) pinTarget = ProtectedTarget.SETTINGS
                        else onSettings()
                    }
                )
            }

            // Recent orders preview
            if (allOrders.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Orders",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "View All",
                        color = NavyPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable(onClick = onOrderHistory)
                    )
                }

                allOrders.take(5).forEach { ow ->
                    val o = ow.order
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenOrder(o.id) },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, CardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = o.orderNumber,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    InvoiceTypeBadge(InvoiceType.fromString(o.invoiceType))
                                    if (o.carNo.isNotBlank()) {
                                        Spacer(Modifier.width(6.dp))
                                        CarNoChip(o.carNo)
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${o.customerCode} — ${o.customerName}".trim(' ', '—'),
                                    fontSize = 13.sp,
                                    color = TextPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${CalcUtils.formatDateTime(o.orderTimestamp)} • ${ow.items.size} items",
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }
                            Text(
                                text = "AED ${CalcUtils.formatMoneyDisplay(o.grandTotal)}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = NavyPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    locked: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = NavyLight,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(22.dp))
                    }
                }
                if (locked) {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = "PIN protected",
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
            Text(subtitle, fontSize = 12.sp, color = TextSecondary)
        }
    }
}
