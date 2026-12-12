package com.android.posanof.ui.transaction.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.android.posanof.data.local.entity.ProductEntity
import com.android.posanof.data.repository.ProductRepository
import com.android.posanof.ui.components.CameraScannerView
import com.android.posanof.ui.components.ManualProductSearchDialog
import com.android.posanof.ui.components.PosBadge
import com.android.posanof.ui.components.PosBorder
import com.android.posanof.ui.components.PosMuted
import com.android.posanof.ui.components.PosOutlineButton
import com.android.posanof.ui.components.PosPrimary
import com.android.posanof.ui.components.PosPrimaryButton
import com.android.posanof.ui.components.PosSoft
import com.android.posanof.ui.components.PosTopBar
import com.android.posanof.ui.components.toRupiah
import com.android.posanof.ui.transaction.POSTransactionViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val ScanBackground = Color(0xFF161D1B)
private val ScanAccent = Color(0xFF5EEAD4)
private const val SCAN_TIMEOUT_MS = 6000L

/**
 * Layar Pindai Barcode di Kasir.
 * Live preview kamera tetap aktif, namun penambahan ke keranjang hanya terjadi
 * ketika tombol "Scan" ditekan dan memproses tepat 1 produk per penekanan.
 */
@Composable
fun POSScannerScreen(
    viewModel: POSTransactionViewModel,
    productRepository: ProductRepository,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onViewCart: () -> Unit = {},
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var showManualDialog by remember { mutableStateOf(false) }
    var unresolvedBarcode by remember { mutableStateOf<String?>(null) }
    var detectedProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var isScanning by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    // --- State Runtime Permission Kamera ---
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
        if (!isGranted) {
            Toast.makeText(context, "Izin kamera diperlukan untuk memindai barcode.", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Hentikan mode scan aktif jika dialog pencarian manual terbuka
    LaunchedEffect(showManualDialog) {
        if (showManualDialog) {
            isScanning = false
        }
    }

    // Timeout agar tombol Scan tidak menggantung selamanya jika tidak ada barcode terbaca
    LaunchedEffect(isScanning, showManualDialog) {
        if (isScanning && !showManualDialog) {
            delay(SCAN_TIMEOUT_MS)
            if (isScanning && !showManualDialog) {
                isScanning = false
                statusMessage = "Barcode belum terbaca. Arahkan kamera lalu tekan Scan lagi."
            }
        }
    }

    val allProducts by productRepository.getAllProducts().collectAsState(initial = emptyList())

    Column(modifier.fillMaxSize().background(ScanBackground)) {
        PosTopBar(title = "Pindai Barcode", onBack = onBack, dark = true)

        // ---- Area kamera ----
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (hasCameraPermission) {
                CameraScannerView(
                    modifier = Modifier.fillMaxSize(),
                    showFrame = false,
                    isScanRequested = isScanning && !showManualDialog,
                    isPaused = showManualDialog,
                    onBarcodeScanned = { scannedBarcode ->
                        if (showManualDialog || !isScanning) return@CameraScannerView
                        isScanning = false

                        coroutineScope.launch {
                            if (showManualDialog) return@launch
                            val product = productRepository.findProductByBarcode(scannedBarcode)
                            if (showManualDialog) return@launch

                            if (product != null) {
                                viewModel.addToCart(product)
                                detectedProduct = product
                                statusMessage = "Ditambahkan ke keranjang (+1)"
                            } else {
                                statusMessage = "Barcode $scannedBarcode belum terdaftar"
                                unresolvedBarcode = scannedBarcode
                                showManualDialog = true
                            }
                        }
                    }
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ScanFrame(isScanning = isScanning)
                    Spacer(Modifier.height(14.dp))

                    if (isScanning) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = ScanAccent
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Sedang memindai barcode...",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    } else {
                        Text(
                            "Arahkan kamera ke barcode, lalu tekan tombol Scan",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        "Akses Kamera Diperlukan",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Aplikasi membutuhkan izin kamera untuk memindai barcode produk.",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    PosPrimaryButton(
                        text = "Berikan Izin Kamera",
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }
                    )
                }
            }
        }

        // ---- Panel hasil & tombol Scan ----
        ScanResultPanel(
            product = detectedProduct,
            statusMessage = statusMessage,
            isScanning = isScanning,
            canScan = hasCameraPermission && !showManualDialog,
            onTriggerScan = {
                statusMessage = null
                isScanning = true
            },
            onManualSearch = {
                isScanning = false
                unresolvedBarcode = null
                showManualDialog = true
            },
            onViewCart = onViewCart
        )
    }

    // Dialog Fallback Pencarian Manual
    if (showManualDialog) {
        ManualProductSearchDialog(
            scannedBarcode = unresolvedBarcode,
            productList = allProducts,
            onProductSelected = { selectedProduct ->
                viewModel.addToCart(selectedProduct)
                detectedProduct = selectedProduct
                statusMessage = "Ditambahkan ke keranjang (+1)"
                showManualDialog = false
                unresolvedBarcode = null
            },
            onDismiss = {
                showManualDialog = false
                unresolvedBarcode = null
            }
        )
    }
}

@Composable
private fun ScanResultPanel(
    product: ProductEntity?,
    statusMessage: String?,
    isScanning: Boolean,
    canScan: Boolean,
    onTriggerScan: () -> Unit,
    onManualSearch: () -> Unit,
    onViewCart: () -> Unit
) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.width(36.dp).height(4.dp).background(PosBorder, CircleShape))
            Spacer(Modifier.height(12.dp))

            // Tombol utama pemicu Scan (1x tekan = 1x scan / +1 qty)
            Button(
                onClick = onTriggerScan,
                enabled = canScan && !isScanning,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PosPrimary,
                    contentColor = Color.White
                )
            ) {
                if (isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Memindai...", fontWeight = FontWeight.SemiBold)
                } else {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Scan", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
            }

            Spacer(Modifier.height(12.dp))

            if (product != null) {
                Column(Modifier.fillMaxWidth()) {
                    PosBadge("Terdeteksi")
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            product.name,
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            product.price.toLong().toRupiah(),
                            fontWeight = FontWeight.Bold,
                            color = PosPrimary
                        )
                    }
                    if (!product.barcode.isNullOrBlank()) {
                        Text("Barcode ${product.barcode}", fontSize = 11.sp, color = PosMuted)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(PosSoft.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CheckCircle, null, tint = PosPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            statusMessage ?: "Ditambahkan ke keranjang",
                            color = PosPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                Text(
                    statusMessage ?: "Belum ada barcode terdeteksi",
                    color = PosMuted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PosOutlineButton("Cari manual", onManualSearch, Modifier.weight(1f))
                PosPrimaryButton("Lihat Keranjang", onViewCart, Modifier.weight(1f))
            }
        }
    }
}

/** Bingkai sudut hijau + garis scan di tengah, sesuai Figma. */
@Composable
private fun ScanFrame(isScanning: Boolean = false) {
    val frameColor = if (isScanning) ScanAccent else ScanAccent.copy(alpha = 0.75f)
    Canvas(Modifier.size(230.dp)) {
        val stroke = if (isScanning) 5.dp.toPx() else 4.dp.toPx()
        val len = 38.dp.toPx()
        val w = size.width
        val h = size.height
        fun line(a: Offset, b: Offset) = drawLine(frameColor, a, b, stroke, StrokeCap.Round)

        // kiri-atas
        line(Offset(0f, 0f), Offset(len, 0f)); line(Offset(0f, 0f), Offset(0f, len))
        // kanan-atas
        line(Offset(w, 0f), Offset(w - len, 0f)); line(Offset(w, 0f), Offset(w, len))
        // kiri-bawah
        line(Offset(0f, h), Offset(len, h)); line(Offset(0f, h), Offset(0f, h - len))
        // kanan-bawah
        line(Offset(w, h), Offset(w - len, h)); line(Offset(w, h), Offset(w, h - len))
        // garis scan
        drawLine(frameColor, Offset(20.dp.toPx(), h / 2), Offset(w - 20.dp.toPx(), h / 2), 2.dp.toPx())
    }
}