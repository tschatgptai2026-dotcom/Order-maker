package com.tokyosat.ordermaker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokyosat.ordermaker.R
import com.tokyosat.ordermaker.data.CompanyIds
import com.tokyosat.ordermaker.data.InvoiceType
import com.tokyosat.ordermaker.ui.theme.BlueAdvance
import com.tokyosat.ordermaker.ui.theme.BlueAdvanceBg
import com.tokyosat.ordermaker.ui.theme.GreenCash
import com.tokyosat.ordermaker.ui.theme.GreenCashBg
import com.tokyosat.ordermaker.ui.theme.NavyLight
import com.tokyosat.ordermaker.ui.theme.NavyPrimary
import com.tokyosat.ordermaker.ui.theme.OrangeCredit
import com.tokyosat.ordermaker.ui.theme.OrangeCreditBg

@Composable
fun CompanyLogo(
    companyId: Long,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val res = if (companyId == CompanyIds.MAHABUB_PERFUMES) {
        R.drawable.logo_mahabub
    } else {
        R.drawable.logo_tokyosat
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White)
            .padding(3.dp),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = res),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(size)
        )
    }
}

@Composable
fun InvoiceTypeBadge(
    type: InvoiceType,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (type) {
        InvoiceType.CREDIT -> OrangeCreditBg to OrangeCredit
        InvoiceType.CASH -> GreenCashBg to GreenCash
        InvoiceType.ADVANCE -> BlueAdvanceBg to BlueAdvance
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = type.label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun CarNoChip(
    carNo: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = NavyLight,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, NavyPrimary.copy(alpha = 0.25f))
    ) {
        Text(
            text = "Car: ${carNo.ifBlank { "-" }}",
            color = NavyPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
