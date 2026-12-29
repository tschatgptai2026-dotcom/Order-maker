package com.tokyosat.ordermaker.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokyosat.ordermaker.data.ItemEntity
import com.tokyosat.ordermaker.data.OrderRepository
import com.tokyosat.ordermaker.data.PrefsManager
import com.tokyosat.ordermaker.ui.theme.CardBorder
import com.tokyosat.ordermaker.ui.theme.DangerRed
import com.tokyosat.ordermaker.ui.theme.NavyPrimary
import com.tokyosat.ordermaker.ui.theme.SurfaceBg
import com.tokyosat.ordermaker.ui.theme.TextPrimary
import com.tokyosat.ordermaker.ui.theme.TextSecondary
import com.tokyosat.ordermaker.util.CalcUtils
import com.tokyosat.ordermaker.util.CsvXlsxImporter
import com.tokyosat.ordermaker.util.ImportResult
import com.tokyosat.ordermaker.util.ShareUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemMasterScreen(
    companyId: Long,
    repository: OrderRepository,
    prefs: PrefsManager,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val company by repository.observeCompany(companyId).collectAsState(initial = null)
    val items by repository.observeItems(companyId).collectAsState(initial = emptyList())
    val settings by prefs.settings.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<ItemEntity?>(null) }
    var showAddEditDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ItemEntity?>(null) }
    var pendingImport by remember { mutableStateOf<ImportResult?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        CsvXlsxImporter.parseFromUri(context, uri, companyId)
                    }
                    if (result.items.isEmpty()) {
                        Toast.makeText(context, "No valid items found in file", Toast.LENGTH_LONG).show()
                    } else {
                        pendingImport = result
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, "Import error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val filtered = remember(items, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) items
        else items.filter {
            it.itemCode.contains(q, ignoreCase = true) ||
                it.itemName.contains(q, ignoreCase = true)
        }
    }

    if (showAddEditDialog) {
        ItemEditDialog(
            companyId = companyId,
            existing = editingItem,
            defaultUnit = settings.defaultUnit,
            onDismiss = {
                showAddEditDialog = false
                editingItem = null
            },
            onSave = { item ->
                scope.launch {
                    repository.saveItem(item)
                    showAddEditDialog = false
                    editingItem = null
                }
            }
        )
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Item?") },
            text = { Text("Remove ${item.itemCode} — ${item.itemName} from this company's item list?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                    onClick = {
                        scope.launch {
                            repository.deleteItem(item)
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

    pendingImport?.let { result ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Import ${result.items.size} Items?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Detected format: ${result.formatLabel}")
                    if (result.skippedRows > 0) {
                        Text("Skipped incomplete rows: ${result.skippedRows}", fontSize = 12.sp, color = TextSecondary)
                    }
                    Text(
                        "Choose 'Merge / Update' to add new items and update prices of matching codes, or 'Replace All' to clear this company's current list first.",
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    onClick = {
                        scope.launch {
                            val count = repository.importItems(companyId, result.items, replaceAll = false)
                            pendingImport = null
                            Toast.makeText(context, "Merged $count items", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text("Merge / Update") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            scope.launch {
                                val count = repository.importItems(companyId, result.items, replaceAll = true)
                                pendingImport = null
                                Toast.makeText(context, "Replaced with $count items", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) { Text("Replace All", color = DangerRed) }
                    TextButton(onClick = { pendingImport = null }) { Text("Cancel") }
                }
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
                        Text("Item List (${items.size})", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(company?.nameEn ?: "", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingItem = null
                    showAddEditDialog = true
                },
                containerColor = NavyPrimary,
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Item")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Import / Template / Export bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        importLauncher.launch(
                            arrayOf(
                                "text/csv",
                                "text/comma-separated-values",
                                "text/plain",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "application/octet-stream",
                                "*/*"
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1.25f)
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import CSV/XLSX", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        val file = CsvXlsxImporter.writeSampleCsvTemplate(context)
                        ShareUtils.shareCsv(context, file, "Share Sample Item Template")
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(0.95f)
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Template", fontSize = 12.sp)
                }
                OutlinedButton(
                    enabled = items.isNotEmpty() && company != null,
                    onClick = {
                        val file = CsvXlsxImporter.exportItemsCsv(context, company!!, items)
                        ShareUtils.shareCsv(context, file, "Export ${company!!.nameEn} Items")
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(0.85f)
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Export", fontSize = 12.sp)
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search by item code or name...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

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
                            text = if (items.isEmpty()) "Item list is empty" else "No matching items",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tap + to add items one by one, or use 'Import CSV/XLSX' with columns: item_code, item_name, price, unit",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, CardBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.itemCode, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NavyPrimary)
                                    Text(item.itemName, fontSize = 14.sp, color = TextPrimary)
                                    Text(
                                        text = "AED ${CalcUtils.formatMoneyDisplay(item.price)} (Excl. VAT)  •  ${item.unit}",
                                        fontSize = 12.sp,
                                        color = TextSecondary
                                    )
                                }
                                IconButton(onClick = {
                                    editingItem = item
                                    showAddEditDialog = true
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = NavyPrimary)
                                }
                                IconButton(onClick = { pendingDelete = item }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DangerRed)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ItemEditDialog(
    companyId: Long,
    existing: ItemEntity?,
    defaultUnit: String,
    onDismiss: () -> Unit,
    onSave: (ItemEntity) -> Unit
) {
    var code by remember { mutableStateOf(existing?.itemCode ?: "") }
    var name by remember { mutableStateOf(existing?.itemName ?: "") }
    var price by remember { mutableStateOf(existing?.price ?: "") }
    var unit by remember { mutableStateOf(existing?.unit ?: defaultUnit) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add New Item" else "Edit Item", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Item Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = CalcUtils.sanitizeDecimalInput(it, 3) },
                        label = { Text("Price (Excl. VAT)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it.uppercase() },
                        label = { Text("Unit") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = code.isNotBlank() && name.isNotBlank(),
                onClick = {
                    onSave(
                        ItemEntity(
                            id = existing?.id ?: 0L,
                            companyId = companyId,
                            itemCode = code.trim().uppercase(),
                            itemName = name.trim(),
                            unit = unit.trim().uppercase().ifEmpty { defaultUnit },
                            price = CalcUtils.formatMoneyPlain(price)
                        )
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
