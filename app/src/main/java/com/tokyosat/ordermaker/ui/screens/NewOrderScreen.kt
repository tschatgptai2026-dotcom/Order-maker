package com.tokyosat.ordermaker.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokyosat.ordermaker.data.CompanyIds
import com.tokyosat.ordermaker.data.CustomerSuggestion
import com.tokyosat.ordermaker.data.DraftOrderLine
import com.tokyosat.ordermaker.data.InvoiceType
import com.tokyosat.ordermaker.data.ItemEntity
import com.tokyosat.ordermaker.data.OrderRepository
import com.tokyosat.ordermaker.data.PrefsManager
import com.tokyosat.ordermaker.ui.theme.BlueAdvance
import com.tokyosat.ordermaker.ui.theme.CardBorder
import com.tokyosat.ordermaker.ui.theme.DangerRed
import com.tokyosat.ordermaker.ui.theme.GreenCash
import com.tokyosat.ordermaker.ui.theme.NavyLight
import com.tokyosat.ordermaker.ui.theme.NavyPrimary
import com.tokyosat.ordermaker.ui.theme.OrangeCredit
import com.tokyosat.ordermaker.ui.theme.SurfaceBg
import com.tokyosat.ordermaker.ui.theme.TextPrimary
import com.tokyosat.ordermaker.ui.theme.TextSecondary
import com.tokyosat.ordermaker.util.AmountInWords
import com.tokyosat.ordermaker.util.CalcUtils
import kotlinx.coroutines.launch
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewOrderScreen(
    companyId: Long,
    editOrderId: Long?,
    duplicateOrderId: Long?,
    repository: OrderRepository,
    prefs: PrefsManager,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val company by repository.observeCompany(companyId).collectAsState(initial = null)
    val catalog by repository.observeItems(companyId).collectAsState(initial = emptyList())
    val settings by prefs.settings.collectAsState()

    val allowFoc = companyId == CompanyIds.MAHABUB_PERFUMES

    // Detect whether the software keyboard is open so we can hide the sticky bottom bar while typing
    val density = LocalDensity.current
    val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0

    var invoiceType by remember { mutableStateOf(InvoiceType.CASH) }
    var carNo by remember { mutableStateOf(settings.carNo) }
    var customerCode by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var lines by remember { mutableStateOf<List<DraftOrderLine>>(emptyList()) }
    var nextLocalId by remember { mutableLongStateOf(1L) }

    var existingOrderNumber by remember { mutableStateOf<String?>(null) }
    var existingTimestamp by remember { mutableStateOf<Long?>(null) }
    var vatRatePercent by remember { mutableStateOf(settings.defaultVatPercent) }

    var customerSuggestions by remember { mutableStateOf<List<CustomerSuggestion>>(emptyList()) }
    var showSuggestions by remember { mutableStateOf(false) }

    var showLineEditor by remember { mutableStateOf(false) }
    var editingLine by remember { mutableStateOf<DraftOrderLine?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(companyId) {
        customerSuggestions = repository.getCustomerSuggestions(companyId)
    }

    LaunchedEffect(editOrderId, duplicateOrderId) {
        val sourceId = editOrderId ?: duplicateOrderId ?: return@LaunchedEffect
        val ow = repository.getOrderWithItems(sourceId) ?: return@LaunchedEffect
        val o = ow.order
        invoiceType = InvoiceType.fromString(o.invoiceType)
        carNo = o.carNo.ifBlank { settings.carNo }
        customerCode = o.customerCode
        customerName = o.customerName
        notes = o.notes
        vatRatePercent = o.vatRatePercent.ifBlank { settings.defaultVatPercent }
        if (editOrderId != null) {
            existingOrderNumber = o.orderNumber
            existingTimestamp = o.orderTimestamp
        }
        var idGen = 1L
        lines = ow.items.map {
            DraftOrderLine(
                localId = idGen++,
                itemCode = it.itemCode,
                itemName = it.itemName,
                unit = it.unit.ifBlank { settings.defaultUnit },
                saleQty = it.saleQty,
                focQty = if (allowFoc) it.focQty else "0",
                unitPrice = it.unitPrice
            )
        }
        nextLocalId = idGen
    }

    val vatRate = remember(vatRatePercent) { CalcUtils.parseDecimal(vatRatePercent.ifBlank { "5" }) }
    val summary = remember(lines, vatRate) { CalcUtils.calculateOrder(lines, vatRate) }

    val filteredCustomers = remember(customerCode, customerSuggestions) {
        val q = customerCode.trim()
        if (q.isEmpty()) emptyList()
        else customerSuggestions.filter {
            it.customerCode.contains(q, ignoreCase = true) ||
                it.customerName.contains(q, ignoreCase = true)
        }.take(5)
    }

    if (showLineEditor) {
        OrderLineDialog(
            catalog = catalog,
            existing = editingLine,
            defaultUnit = settings.defaultUnit,
            vatRate = vatRate,
            allowFoc = allowFoc,
            onDismiss = {
                showLineEditor = false
                editingLine = null
            },
            onSave = { savedLine ->
                val cleanedLine = if (allowFoc) savedLine else savedLine.copy(focQty = "0")
                lines = if (editingLine == null) {
                    lines + cleanedLine.copy(localId = nextLocalId++)
                } else {
                    lines.map { if (it.localId == editingLine!!.localId) cleanedLine else it }
                }
                showLineEditor = false
                editingLine = null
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
                        Text(
                            text = when {
                                editOrderId != null -> "Edit Order ${existingOrderNumber.orEmpty()}"
                                duplicateOrderId != null -> "Duplicate Order"
                                else -> "New Order"
                            },
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = company?.nameEn ?: "",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            )
        },
        bottomBar = {
            // Hide the bottom summary bar while keyboard is open so Notes/fields never hide under it
            if (!isKeyboardOpen) {
                Surface(
                    color = Color.White,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Subtotal: AED ${CalcUtils.formatMoneyDisplay(summary.subtotal)}", fontSize = 12.sp, color = TextSecondary)
                            Text("VAT ${CalcUtils.formatQty(vatRate)}%: AED ${CalcUtils.formatMoneyDisplay(summary.vatTotal)}", fontSize = 12.sp, color = TextSecondary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("GRAND TOTAL", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                                Text(
                                    text = "AED ${CalcUtils.formatMoneyDisplay(summary.grandTotal)}",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary
                                )
                            }
                            Button(
                                enabled = !isSaving && lines.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                shape = RoundedCornerShape(10.dp),
                                onClick = {
                                    if (customerCode.isBlank() && customerName.isBlank()) {
                                        Toast.makeText(context, "Please enter Customer Code or Name", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    isSaving = true
                                    scope.launch {
                                        try {
                                            val savedId = repository.saveOrder(
                                                existingOrderId = editOrderId,
                                                companyId = companyId,
                                                invoiceType = invoiceType,
                                                carNo = carNo,
                                                salesmanId = settings.salesmanId,
                                                salesmanName = settings.salesmanName,
                                                customerCode = customerCode,
                                                customerName = customerName,
                                                notes = notes,
                                                vatRatePercent = vatRatePercent,
                                                lines = lines,
                                                existingOrderNumber = existingOrderNumber,
                                                existingTimestamp = existingTimestamp
                                            )
                                            onSaved(savedId)
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Failed to save: ${e.message}", Toast.LENGTH_LONG).show()
                                        } finally {
                                            isSaving = false
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isSaving) "Saving..." else "Save & Share")
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Invoice Type + Car No. Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Invoice Type", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Car No:", fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(6.dp))
                            OutlinedTextField(
                                value = carNo,
                                onValueChange = { carNo = it },
                                singleLine = true,
                                placeholder = { Text("e.g. 15", fontSize = 12.sp) },
                                modifier = Modifier.width(86.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InvoiceType.entries.forEach { type ->
                            val selected = type == invoiceType
                            val activeColor = when (type) {
                                InvoiceType.CREDIT -> OrangeCredit
                                InvoiceType.CASH -> GreenCash
                                InvoiceType.ADVANCE -> BlueAdvance
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { invoiceType = type },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) activeColor else SurfaceBg,
                                border = BorderStroke(1.dp, if (selected) activeColor else CardBorder)
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = type.label,
                                        color = if (selected) Color.White else TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Customer Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Customer Details", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customerCode,
                        onValueChange = {
                            customerCode = it
                            showSuggestions = true
                            val exact = customerSuggestions.firstOrNull { s ->
                                s.customerCode.equals(it.trim(), ignoreCase = true)
                            }
                            if (exact != null && customerName.isBlank()) {
                                customerName = exact.customerName
                            }
                        },
                        label = { Text("Customer Code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (showSuggestions && filteredCustomers.isNotEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = NavyLight,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Column {
                                filteredCustomers.forEach { s ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                customerCode = s.customerCode
                                                customerName = s.customerName
                                                showSuggestions = false
                                            }
                                            .padding(horizontal = 12.dp, vertical = 9.dp)
                                    ) {
                                        Text(s.customerCode, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NavyPrimary)
                                        Spacer(Modifier.width(8.dp))
                                        Text(s.customerName, fontSize = 13.sp, color = TextPrimary)
                                    }
                                    HorizontalDivider(color = CardBorder)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = {
                            customerName = it
                            showSuggestions = false
                        },
                        label = { Text("Customer Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Items Header + Add Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Order Items (${lines.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    if (lines.isNotEmpty()) {
                        val qtyText = if (allowFoc) {
                            val totalCombined = summary.totalSaleQty.add(summary.totalFocQty)
                            "Sale: ${CalcUtils.formatQty(summary.totalSaleQty)} • FOC: ${CalcUtils.formatQty(summary.totalFocQty)} • Total Qty: ${CalcUtils.formatQty(totalCombined)}"
                        } else {
                            "Total Qty: ${CalcUtils.formatQty(summary.totalSaleQty)}"
                        }
                        Text(
                            text = qtyText,
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }
                Button(
                    onClick = {
                        editingLine = null
                        showLineEditor = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Item")
                }
            }

            if (lines.isEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            editingLine = null
                            showLineEditor = true
                        },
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
                        Text("No items added yet", fontWeight = FontWeight.SemiBold, color = TextPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tap 'Add Item' to search and select from the official price list",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                summary.lines.forEachIndexed { idx, calcLine ->
                    val line = calcLine.line
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, CardBorder)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "${idx + 1}.",
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary,
                                    fontSize = 13.sp,
                                    modifier = Modifier.width(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${line.itemCode} — ${line.itemName}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = TextPrimary
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    val detailText = if (allowFoc) {
                                        val rowTotalQty = calcLine.saleQty.add(calcLine.focQty)
                                        "Sale: ${CalcUtils.formatQty(calcLine.saleQty)} • FOC: ${CalcUtils.formatQty(calcLine.focQty)} • Total: ${CalcUtils.formatQty(rowTotalQty)} ${line.unit} • Price: ${CalcUtils.formatMoneyDisplay(calcLine.unitPrice)}"
                                    } else {
                                        "Qty: ${CalcUtils.formatQty(calcLine.saleQty)} ${line.unit} • Price: ${CalcUtils.formatMoneyDisplay(calcLine.unitPrice)}"
                                    }
                                    Text(
                                        text = detailText,
                                        fontSize = 12.sp,
                                        color = TextSecondary
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingLine = line
                                        showLineEditor = true
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = NavyPrimary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        lines = lines.filterNot { it.localId == line.localId }
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove", tint = DangerRed, modifier = Modifier.size(18.dp))
                                }
                            }
                            HorizontalDivider(
                                color = CardBorder,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Sub: ${CalcUtils.formatMoneyDisplay(calcLine.lineSubtotal)}",
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                                Text(
                                    text = "VAT ${CalcUtils.formatQty(vatRate)}%: ${CalcUtils.formatMoneyDisplay(calcLine.lineVat)}",
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                                Text(
                                    text = "Total: AED ${CalcUtils.formatMoneyDisplay(calcLine.lineTotal)}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary
                                )
                            }
                        }
                    }
                }

                // Amount in words preview
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFCFAF4)),
                    border = BorderStroke(1.dp, Color(0xFFE5D29A))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "AMOUNT IN WORDS",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF8C6B0D)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = AmountInWords.toAedWords(summary.grandTotal),
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                    }
                }
            }

            // Notes
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes / Remarks (optional)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )

            // Extra scroll breathing room below Notes
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun OrderLineDialog(
    catalog: List<ItemEntity>,
    existing: DraftOrderLine?,
    defaultUnit: String,
    vatRate: BigDecimal,
    allowFoc: Boolean,
    onDismiss: () -> Unit,
    onSave: (DraftOrderLine) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var itemCode by remember { mutableStateOf(existing?.itemCode ?: "") }
    var itemName by remember { mutableStateOf(existing?.itemName ?: "") }
    var unit by remember { mutableStateOf(existing?.unit ?: defaultUnit) }
    var saleQty by remember { mutableStateOf(existing?.saleQty ?: "1") }
    var focQty by remember { mutableStateOf(if (allowFoc) (existing?.focQty ?: "0") else "0") }
    var unitPrice by remember { mutableStateOf(existing?.unitPrice ?: "") }
    var companyDefaultPrice by remember {
        mutableStateOf(
            catalog.firstOrNull { it.itemCode.equals(existing?.itemCode ?: "", ignoreCase = true) }?.price
                ?: existing?.unitPrice.orEmpty()
        )
    }
    var showCatalogPicker by remember { mutableStateOf(existing == null) }

    val filteredCatalog = remember(searchQuery, catalog) {
        val q = searchQuery.trim()
        if (q.isEmpty()) catalog.take(60)
        else catalog.filter {
            it.itemCode.contains(q, ignoreCase = true) ||
                it.itemName.contains(q, ignoreCase = true)
        }.take(60)
    }

    val previewLine = CalcUtils.calculateLine(
        DraftOrderLine(0L, itemCode, itemName, unit, saleQty, if (allowFoc) focQty else "0", unitPrice),
        vatRate
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (existing == null) "Select Item" else "Edit Item", fontWeight = FontWeight.Bold)
                if (existing == null && !showCatalogPicker) {
                    TextButton(onClick = { showCatalogPicker = true }) {
                        Text("Change Item")
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
            ) {
                if (showCatalogPicker) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search code or name...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredCatalog, key = { it.id }) { item ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        itemCode = item.itemCode
                                        itemName = item.itemName
                                        unit = item.unit.ifBlank { defaultUnit }
                                        unitPrice = item.price
                                        companyDefaultPrice = item.price
                                        showCatalogPicker = false
                                    },
                                color = SurfaceBg,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, CardBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.itemCode, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = NavyPrimary)
                                        Text(item.itemName, fontSize = 13.sp, color = TextPrimary)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("AED ${CalcUtils.formatMoneyDisplay(item.price)}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(item.unit, fontSize = 10.sp, color = TextSecondary)
                                    }
                                }
                            }
                        }
                        if (filteredCatalog.isEmpty()) {
                            item {
                                Text(
                                    "No matching items found in the official price list.",
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = SurfaceBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(itemCode, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = NavyPrimary)
                                Text(itemName, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = TextPrimary)
                                if (companyDefaultPrice.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "Company Price: AED ${CalcUtils.formatMoneyDisplay(companyDefaultPrice)} / $unit (Excl. VAT)",
                                        fontSize = 11.sp,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }

                        // Step 1: Set Qty (+ FOC only for Mahabub Perfumes)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = saleQty,
                                onValueChange = { saleQty = CalcUtils.sanitizeDecimalInput(it, 3) },
                                label = { Text(if (allowFoc) "Sale Qty ($unit)" else "Qty ($unit)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            if (allowFoc) {
                                OutlinedTextField(
                                    value = focQty,
                                    onValueChange = { focQty = CalcUtils.sanitizeDecimalInput(it, 3) },
                                    label = { Text("FOC Qty") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (allowFoc) {
                            val totalQty = previewLine.saleQty.add(previewLine.focQty)
                            Text(
                                text = "Total Qty (Sale + FOC): ${CalcUtils.formatQty(totalQty)} $unit",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NavyPrimary
                            )
                        }

                        // Step 2: Price for this customer (pre-filled with company price, editable!)
                        OutlinedTextField(
                            value = unitPrice,
                            onValueChange = { unitPrice = CalcUtils.sanitizeDecimalInput(it, 3) },
                            label = { Text("Price (AED, Excl. VAT)") },
                            supportingText = {
                                Text("Editable for this customer (does not change master price list)")
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Surface(
                            color = NavyLight,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Subtotal", fontSize = 12.sp, color = TextSecondary)
                                    Text("AED ${CalcUtils.formatMoneyDisplay(previewLine.lineSubtotal)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("VAT ${CalcUtils.formatQty(vatRate)}%", fontSize = 12.sp, color = TextSecondary)
                                    Text("AED ${CalcUtils.formatMoneyDisplay(previewLine.lineVat)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                                HorizontalDivider(color = CardBorder, modifier = Modifier.padding(vertical = 4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Line Total", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                    Text("AED ${CalcUtils.formatMoneyDisplay(previewLine.lineTotal)}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!showCatalogPicker) {
                Button(
                    enabled = itemCode.isNotBlank() || itemName.isNotBlank(),
                    onClick = {
                        onSave(
                            DraftOrderLine(
                                localId = existing?.localId ?: 0L,
                                itemCode = itemCode.trim().uppercase().ifEmpty { "ITEM" },
                                itemName = itemName.trim().ifEmpty { itemCode.trim() },
                                unit = unit.trim().uppercase().ifEmpty { defaultUnit },
                                saleQty = saleQty.ifBlank { "0" },
                                focQty = if (allowFoc) focQty.ifBlank { "0" } else "0",
                                unitPrice = CalcUtils.formatMoneyPlain(unitPrice)
                            )
                        )
                    }
                ) {
                    Text(if (existing == null) "Add" else "Update")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
