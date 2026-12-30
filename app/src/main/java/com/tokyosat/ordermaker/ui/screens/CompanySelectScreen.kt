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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokyosat.ordermaker.data.CompanyEntity
import com.tokyosat.ordermaker.data.CompanyIds
import com.tokyosat.ordermaker.data.OrderRepository
import com.tokyosat.ordermaker.data.PrefsManager
import com.tokyosat.ordermaker.ui.components.CompanyLogo
import com.tokyosat.ordermaker.ui.components.SalesmanIdDialog
import com.tokyosat.ordermaker.ui.theme.CardBorder
import com.tokyosat.ordermaker.ui.theme.GoldAccent
import com.tokyosat.ordermaker.ui.theme.NavyDark
import com.tokyosat.ordermaker.ui.theme.NavyPrimary
import com.tokyosat.ordermaker.ui.theme.SurfaceBg
import com.tokyosat.ordermaker.ui.theme.TextPrimary
import com.tokyosat.ordermaker.ui.theme.TextSecondary

@Composable
fun CompanySelectScreen(
    repository: OrderRepository,
    prefs: PrefsManager,
    onCompanySelected: (Long) -> Unit
) {
    val companies by repository.observeCompanies().collectAsState(initial = emptyList())
    val settings by prefs.settings.collectAsState()
    var showSalesmanDialog by remember { mutableStateOf(false) }

    if (showSalesmanDialog) {
        SalesmanIdDialog(
            currentId = settings.salesmanId,
            currentName = settings.salesmanName,
            currentCarNo = settings.carNo,
            onDismiss = { showSalesmanDialog = false },
            onSave = { id, name, car ->
                prefs.setSalesmanProfile(id, name, car)
                showSalesmanDialog = false
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceBg)
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        // Header banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(NavyDark, NavyPrimary))
                )
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "100% OFFLINE ORDER MAKER",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Select Company",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Choose which company you want to create orders for",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                Surface(
                    color = GoldAccent,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.clickable { showSalesmanDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Badge,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        val badgeLabel = buildString {
                            if (settings.salesmanId.isNotBlank()) append("ID: ${settings.salesmanId}")
                            if (settings.carNo.isNotBlank()) {
                                if (isNotEmpty()) append("  •  ")
                                append("Car: ${settings.carNo}")
                            }
                        }.ifBlank { "Tap to Create / Set Salesman ID" }
                        Text(
                            text = badgeLabel,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            companies.forEach { company ->
                CompanyCard(
                    company = company,
                    onClick = { onCompanySelected(company.id) }
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "All orders, items, and PDFs are stored offline on this phone.\nYou can switch between companies anytime.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CompanyCard(
    company: CompanyEntity,
    onClick: () -> Unit
) {
    val accent = if (company.id == CompanyIds.MAHABUB_PERFUMES) GoldAccent else NavyPrimary
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.2.dp, CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompanyLogo(companyId = company.id, size = 64.dp)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = company.nameAr,
                    color = accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = company.nameEn,
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "TRN: ${company.trn}",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Text(
                    text = "Order Prefix: ${company.orderPrefix}  •  Shop ${company.shopNo}",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(accent.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Open",
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
