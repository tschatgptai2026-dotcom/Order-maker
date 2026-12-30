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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokyosat.ordermaker.BuildConfig
import com.tokyosat.ordermaker.data.OrderRepository
import com.tokyosat.ordermaker.data.PrefsManager
import com.tokyosat.ordermaker.ui.theme.CardBorder
import com.tokyosat.ordermaker.ui.theme.DangerRed
import com.tokyosat.ordermaker.ui.theme.GreenCash
import com.tokyosat.ordermaker.ui.theme.NavyPrimary
import com.tokyosat.ordermaker.ui.theme.SurfaceBg
import com.tokyosat.ordermaker.ui.theme.TextSecondary
import com.tokyosat.ordermaker.util.AppUpdateChecker
import com.tokyosat.ordermaker.util.BackupManager
import com.tokyosat.ordermaker.util.CalcUtils
import com.tokyosat.ordermaker.util.ShareUtils
import com.tokyosat.ordermaker.util.UpdateCheckOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    companyId: Long,
    repository: OrderRepository,
    prefs: PrefsManager,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by prefs.settings.collectAsState()
    val company by repository.observeCompany(companyId).collectAsState(initial = null)

    var carNo by remember(settings.carNo) { mutableStateOf(settings.carNo) }
    var salesmanId by remember(settings.salesmanId) { mutableStateOf(settings.salesmanId) }
    var salesmanName by remember(settings.salesmanName) { mutableStateOf(settings.salesmanName) }
    var vatPercent by remember(settings.defaultVatPercent) { mutableStateOf(settings.defaultVatPercent) }
    var defaultUnit by remember(settings.defaultUnit) { mutableStateOf(settings.defaultUnit) }
    var appUpdateUrl by remember(settings.appUpdateUrl) { mutableStateOf(settings.appUpdateUrl) }
    var isTestingUpdate by remember { mutableStateOf(false) }

    var nameEn by remember { mutableStateOf("") }
    var tel by remember { mutableStateOf("") }
    var fax by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var trn by remember { mutableStateOf("") }
    var address1 by remember { mutableStateOf("") }
    var address2 by remember { mutableStateOf("") }
    var orderPrefix by remember { mutableStateOf("") }
    var nextSeq by remember { mutableStateOf("1") }

    var showPinDialog by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<android.net.Uri?>(null) }

    LaunchedEffect(company) {
        company?.let { c ->
            nameEn = c.nameEn
            tel = c.tel
            fax = c.fax
            email = c.email
            trn = c.trn
            address1 = c.addressLine1
            address2 = c.addressLine2
            orderPrefix = c.orderPrefix
            nextSeq = c.nextOrderSeq.toString()
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
        }
    }

    if (showPinDialog) {
        SetPinDialog(
            hasExistingPin = settings.isPinEnabled,
            onDismiss = { showPinDialog = false },
            onSave = { newPin ->
                prefs.setManagerPin(newPin)
                showPinDialog = false
                Toast.makeText(
                    context,
                    if (newPin.isBlank()) "Manager PIN disabled" else "Manager PIN saved",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text("Restore Backup?") },
            text = { Text("This will replace all current items, orders, and company details with the selected backup ZIP file.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                    onClick = {
                        pendingRestoreUri = null
                        scope.launch {
                            try {
                                val summary = withContext(Dispatchers.IO) {
                                    BackupManager.restoreBackupZip(context, uri, repository, prefs)
                                }
                                Toast.makeText(
                                    context,
                                    "Restored ${summary.itemCount} items & ${summary.orderCount} orders",
                                    Toast.LENGTH_LONG
                                ).show()
                            } catch (e: Exception) {
                                Toast.makeText(context, "Restore failed: ${e.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                ) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) { Text("Cancel") }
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
                title = { Text("Settings", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // General App Settings
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Salesman ID & Order Defaults", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = salesmanId,
                            onValueChange = { salesmanId = it.uppercase() },
                            label = { Text("Salesman ID") },
                            placeholder = { Text("SM-01") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = carNo,
                            onValueChange = { carNo = it },
                            label = { Text("Car No.") },
                            placeholder = { Text("15") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = salesmanName,
                        onValueChange = { salesmanName = it },
                        label = { Text("Salesman Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = vatPercent,
                            onValueChange = { vatPercent = CalcUtils.sanitizeDecimalInput(it, 2) },
                            label = { Text("VAT %") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = defaultUnit,
                            onValueChange = { defaultUnit = it.uppercase() },
                            label = { Text("Default Unit") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        onClick = {
                            prefs.setSalesmanProfile(salesmanId, salesmanName, carNo)
                            prefs.setVatPercent(vatPercent)
                            prefs.setDefaultUnit(defaultUnit)
                            Toast.makeText(context, "Profile & defaults saved", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Defaults")
                    }
                }
            }

            // App Update Link Card (Admin sets Google Drive / APK URL)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Sync, contentDescription = null, tint = GreenCash, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("App Update Link (Admin Only)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Text(
                        "Current Version: v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE}). Paste a Google Drive link to your update JSON file (or a direct APK link). When salesmen tap 'Check for App Update', they can install the new version with updated prices and new items.",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = appUpdateUrl,
                        onValueChange = { appUpdateUrl = it },
                        label = { Text("Google Drive / Update URL") },
                        placeholder = { Text("https://drive.google.com/file/d/...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                            onClick = {
                                prefs.setAppUpdateUrl(appUpdateUrl)
                                Toast.makeText(context, "Update link saved", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save Link", fontSize = 12.sp)
                        }
                        Button(
                            modifier = Modifier.weight(1f),
                            enabled = !isTestingUpdate,
                            colors = ButtonDefaults.buttonColors(containerColor = GreenCash),
                            onClick = {
                                prefs.setAppUpdateUrl(appUpdateUrl)
                                if (appUpdateUrl.isBlank()) {
                                    Toast.makeText(context, "Paste a link first.", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                isTestingUpdate = true
                                scope.launch {
                                    try {
                                        val outcome = withContext(Dispatchers.IO) {
                                            AppUpdateChecker.checkForUpdate(
                                                rawUrl = appUpdateUrl,
                                                currentVersionCode = BuildConfig.VERSION_CODE,
                                                currentVersionName = BuildConfig.VERSION_NAME
                                            )
                                        }
                                        prefs.markUpdateCheckedNow()
                                        val msg = when (outcome) {
                                            is UpdateCheckOutcome.UpdateAvailable -> "New update found: v${outcome.versionName}!"
                                            is UpdateCheckOutcome.UpToDate -> "Link OK — already on latest v${outcome.currentVersionName}."
                                            is UpdateCheckOutcome.OpenDirectLink -> "Direct download link ready!"
                                        }
                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Check failed: ${e.message}", Toast.LENGTH_LONG).show()
                                    } finally {
                                        isTestingUpdate = false
                                    }
                                }
                            }
                        ) {
                            if (isTestingUpdate) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
                            } else {
                                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(4.dp))
                            Text("Test Link", fontSize = 12.sp)
                        }
                    }
                }
            }

            // Manager PIN Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Manager PIN Lock", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                        Text(
                            text = if (settings.isPinEnabled) {
                                "PIN is ON — Settings is protected."
                            } else {
                                "PIN is OFF — Anyone can open Settings."
                            },
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                        OutlinedButton(
                            onClick = { showPinDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (settings.isPinEnabled) "Change or Remove PIN" else "Set Manager PIN")
                        }
                }
            }

            // Backup & Restore Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Backup & Restore", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        "Save all items, order history, and company settings into one ZIP file (share to Google Drive, WhatsApp, or save on phone).",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                            onClick = {
                                scope.launch {
                                    try {
                                        val file = withContext(Dispatchers.IO) {
                                            BackupManager.createBackupZip(context, repository, prefs)
                                        }
                                        ShareUtils.shareZip(context, file)
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Backup failed: ${e.message}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Backup ZIP", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                            }
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Restore ZIP", fontSize = 12.sp)
                        }
                    }
                }
            }

            // Company Profile Card
            if (company != null) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Company Profile (PDF Header)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text("Company Name (English)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = trn, onValueChange = { trn = it }, label = { Text("TRN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = tel, onValueChange = { tel = it }, label = { Text("Telephone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = fax, onValueChange = { fax = it }, label = { Text("Fax") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = address1, onValueChange = { address1 = it }, label = { Text("Address Line 1") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = address2, onValueChange = { address2 = it }, label = { Text("Address Line 2") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = orderPrefix, onValueChange = { orderPrefix = it.uppercase() }, label = { Text("Order Prefix") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(
                                value = nextSeq,
                                onValueChange = { nextSeq = it.filter(Char::isDigit) },
                                label = { Text("Next Order #") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                scope.launch {
                                    repository.updateCompany(
                                        company!!.copy(
                                            nameEn = nameEn.trim(),
                                            trn = trn.trim(),
                                            tel = tel.trim(),
                                            fax = fax.trim(),
                                            email = email.trim(),
                                            addressLine1 = address1.trim(),
                                            addressLine2 = address2.trim(),
                                            orderPrefix = orderPrefix.trim().ifEmpty { company!!.orderPrefix },
                                            nextOrderSeq = nextSeq.toIntOrNull()?.coerceAtLeast(1) ?: company!!.nextOrderSeq
                                        )
                                    )
                                    Toast.makeText(context, "Company profile updated", Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Text("Save Company Profile")
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SetPinDialog(
    hasExistingPin: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (hasExistingPin) "Update Manager PIN" else "Set Manager PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Choose a 4 to 6 digit PIN.", fontSize = 13.sp, color = TextSecondary)
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pin = it; error = null } },
                    label = { Text("New PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { confirmPin = it; error = null } },
                    label = { Text("Confirm PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error!!, color = DangerRed, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        pin.length < 4 -> error = "PIN must be at least 4 digits."
                        pin != confirmPin -> error = "PINs do not match."
                        else -> onSave(pin)
                    }
                }
            ) { Text("Save PIN") }
        },
        dismissButton = {
            Row {
                if (hasExistingPin) {
                    TextButton(onClick = { onSave("") }) {
                        Text("Disable PIN", color = DangerRed)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
