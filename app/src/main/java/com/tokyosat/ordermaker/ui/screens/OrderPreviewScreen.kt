package com.tokyosat.ordermaker.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tokyosat.ordermaker.data.OrderRepository
import com.tokyosat.ordermaker.data.OrderWithItems
import com.tokyosat.ordermaker.ui.theme.CardBorder
import com.tokyosat.ordermaker.ui.theme.GreenCash
import com.tokyosat.ordermaker.ui.theme.NavyPrimary
import com.tokyosat.ordermaker.ui.theme.SurfaceBg
import com.tokyosat.ordermaker.ui.theme.TextSecondary
import com.tokyosat.ordermaker.util.PdfGenerator
import com.tokyosat.ordermaker.util.ShareUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderPreviewScreen(
    orderId: Long,
    repository: OrderRepository,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var orderData by remember { mutableStateOf<OrderWithItems?>(null) }
    var pdfFile by remember { mutableStateOf<File?>(null) }
    var pageBitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSharingJpeg by remember { mutableStateOf(false) }

    LaunchedEffect(orderId) {
        isLoading = true
        errorMsg = null
        try {
            val ow = repository.getOrderWithItems(orderId)
            if (ow == null) {
                errorMsg = "Order not found."
            } else {
                val company = repository.getCompany(ow.order.companyId)
                if (company == null) {
                    errorMsg = "Company profile missing."
                } else {
                    orderData = ow
                    val generated = withContext(Dispatchers.IO) {
                        PdfGenerator.generateOrderPdf(context, company, ow)
                    }
                    pdfFile = generated
                    val rendered = withContext(Dispatchers.IO) {
                        renderPdfPages(generated)
                    }
                    pageBitmaps = rendered
                }
            }
        } catch (e: Exception) {
            errorMsg = e.message ?: "Failed to generate PDF"
        } finally {
            isLoading = false
        }
    }

    DisposableEffect(pageBitmaps) {
        val current = pageBitmaps
        onDispose {
            current.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    Scaffold(
        containerColor = SurfaceBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NavyPrimary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = orderData?.order?.orderNumber ?: "Order Preview",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (pageBitmaps.isNotEmpty()) {
                            Text(
                                text = "${pageBitmaps.size} page${if (pageBitmaps.size > 1) "s" else ""} • Share JPEG or PDF",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }
                },
                actions = {
                    orderData?.let { ow ->
                        IconButton(onClick = { onEdit(ow.order.companyId) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Order")
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (pdfFile != null && orderData != null && pageBitmaps.isNotEmpty()) {
                Surface(
                    color = Color.White,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            enabled = !isSharingJpeg,
                            colors = ButtonDefaults.buttonColors(containerColor = GreenCash),
                            shape = RoundedCornerShape(10.dp),
                            onClick = {
                                isSharingJpeg = true
                                scope.launch {
                                    try {
                                        val jpegFile = withContext(Dispatchers.IO) {
                                            saveBitmapsAsJpeg(
                                                context.filesDir,
                                                pdfFile!!.nameWithoutExtension,
                                                pageBitmaps
                                            )
                                        }
                                        ShareUtils.shareJpeg(context, jpegFile, orderData!!.order.orderNumber)
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "JPEG error: ${e.message}", Toast.LENGTH_LONG).show()
                                    } finally {
                                        isSharingJpeg = false
                                    }
                                }
                            }
                        ) {
                            if (isSharingJpeg) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("Share JPEG", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                            shape = RoundedCornerShape(10.dp),
                            onClick = {
                                try {
                                    ShareUtils.sharePdf(context, pdfFile!!, orderData!!.order.orderNumber)
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Share error: ${e.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share PDF", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    ) { padding ->
        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = NavyPrimary)
                        Spacer(Modifier.height(12.dp))
                        Text("Generating Order...", color = TextSecondary)
                    }
                }
            }
            errorMsg != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(errorMsg!!, color = Color.Red)
                }
            }
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    pageBitmaps.forEachIndexed { idx, bmp ->
                        Card(
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, CardBorder),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Order Page ${idx + 1}",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(bmp.width.toFloat() / bmp.height.toFloat())
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

private fun renderPdfPages(file: File): List<Bitmap> {
    val result = mutableListOf<Bitmap>()
    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    pfd.use {
        PdfRenderer(it).use { renderer ->
            for (i in 0 until renderer.pageCount) {
                renderer.openPage(i).use { page ->
                    val scale = 2.4f
                    val width = (page.width * scale).toInt()
                    val height = (page.height * scale).toInt()
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    result.add(bitmap)
                }
            }
        }
    }
    return result
}

private fun saveBitmapsAsJpeg(filesDir: File, baseName: String, pages: List<Bitmap>): File {
    val dir = File(filesDir, "pdfs").apply { mkdirs() }
    val outFile = File(dir, "$baseName.jpg")

    val bitmapToSave = if (pages.size == 1) {
        pages.first()
    } else {
        val gap = 24
        val width = pages.maxOf { it.width }
        val totalHeight = pages.sumOf { it.height } + gap * (pages.size - 1)
        val combined = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(combined)
        canvas.drawColor(android.graphics.Color.WHITE)
        var y = 0f
        for (page in pages) {
            canvas.drawBitmap(page, 0f, y, null)
            y += page.height + gap
        }
        combined
    }

    FileOutputStream(outFile).use { fos ->
        bitmapToSave.compress(Bitmap.CompressFormat.JPEG, 92, fos)
    }

    if (pages.size > 1 && bitmapToSave !== pages.first()) {
        bitmapToSave.recycle()
    }
    return outFile
}
