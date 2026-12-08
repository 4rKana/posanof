package com.android.posanof.ui.transaction

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import com.android.posanof.data.local.QrisMode
import com.android.posanof.data.local.SettingsManager
import com.android.posanof.util.QrisGenerator
import java.io.File
import com.android.posanof.util.ReportExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.posanof.data.local.entity.ProductEntity
import com.android.posanof.ui.components.PosBackground
import com.android.posanof.ui.components.PosBadge
import com.android.posanof.ui.components.PosBorder
import com.android.posanof.ui.components.PosCard
import com.android.posanof.ui.components.PosDanger
import com.android.posanof.ui.components.PosInk
import com.android.posanof.ui.components.PosMuted
import com.android.posanof.ui.components.PosPrimary
import com.android.posanof.ui.components.PosPrimaryButton
import com.android.posanof.ui.components.PosSegmented
import com.android.posanof.ui.components.PosSoft
import com.android.posanof.ui.components.PosTextField
import com.android.posanof.ui.components.PosTopBar
import com.android.posanof.ui.components.PosWarningBox
import com.android.posanof.ui.components.toRupiah

// =====================================================================
// ROUTE: menghubungkan CartScreen dengan POSTransactionViewModel
// =====================================================================
@Composable
fun CartRoute(
    viewModel: POSTransactionViewModel,
    settingsManager: SettingsManager,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val items by viewModel.cartItems.collectAsState()
    val subtotal by viewModel.subtotal.collectAsState()
    val discountPercent by viewModel.discountPercent.collectAsState()
    val discountAmount by viewModel.discountAmount.collectAsState()
    val isCustomDiscount by viewModel.isCustomDiscountActive.collectAsState()
    val taxEnabled by viewModel.taxEnabled.collectAsState()
    val taxPercent by viewModel.taxPercent.collectAsState()
    val taxAmount by viewModel.taxAmount.collectAsState()
    val total by viewModel.totalAmount.collectAsState()
    val cashAmount by viewModel.cashAmount.collectAsState()
    val changeAmount by viewModel.changeAmount.collectAsState()
    val method by viewModel.selectedPaymentMethod.collectAsState()
    val customerName by viewModel.customerName.collectAsState()
    val customerPhone by viewModel.customerPhone.collectAsState()
    val checkoutResult by viewModel.checkoutResult.collectAsState()

    DisposableEffect(Unit) {
        onDispose {
            if (viewModel.checkoutResult.value is CheckoutResult.Success) {
                viewModel.resetCheckoutResult()
            }
        }
    }

    // Setelah checkout sukses, ViewModel mengosongkan keranjang, uang, dan data pelanggan.
    // Jadi datanya dicatat dulu sesaat sebelum checkout untuk layar sukses dan struk.
    var snapSubtotal by rememberSaveable { mutableStateOf(0.0) }
    var snapDiscountPercent by rememberSaveable { mutableStateOf(0) }
    var snapDiscount by rememberSaveable { mutableStateOf(0.0) }
    var snapTaxEnabled by rememberSaveable { mutableStateOf(false) }
    var snapTaxPercent by rememberSaveable { mutableStateOf(SettingsManager.DEFAULT_TAX_PERCENT) }
    var snapTax by rememberSaveable { mutableStateOf(0.0) }
    var snapTotal by rememberSaveable { mutableStateOf(0.0) }
    var snapCash by rememberSaveable { mutableStateOf(0.0) }
    var snapMethod by rememberSaveable { mutableStateOf("TUNAI") }
    var snapName by rememberSaveable { mutableStateOf("") }
    var snapPhone by rememberSaveable { mutableStateOf("") }
    var snapTime by rememberSaveable { mutableStateOf(0L) }
    var snapItems by rememberSaveable { mutableStateOf("") }
    
    val storeName by settingsManager.storeName.collectAsState()

    val result = checkoutResult
    if (result is CheckoutResult.Success) {
        val finish = {
            viewModel.resetCheckoutResult()
            onBack()
        }
        BackHandler(onBack = finish)

        val rows = mutableListOf<Pair<String, String>>()
        rows.add("No. Transaksi" to "#" + result.transactionId.toString().padStart(4, '0'))
        rows.add("Tanggal" to formatReceiptDate(snapTime))
        rows.add("Subtotal" to snapSubtotal.toLong().toRupiah())
        if (snapDiscount > 0.0) {
            rows.add("Diskon ($snapDiscountPercent%)" to "-${snapDiscount.toLong().toRupiah()}")
        }
        if (snapTaxEnabled && snapTax > 0.0) {
            rows.add("PPN (${SettingsManager.formatPercent(snapTaxPercent)})" to snapTax.toLong().toRupiah())
        }
        when (snapMethod) {
            "TUNAI" -> {
                rows.add("Metode" to "Tunai")
                rows.add("Uang diterima" to snapCash.toLong().toRupiah())
                rows.add("Kembalian" to result.changeAmount.toLong().toRupiah())
            }
            "QRIS" -> {
                rows.add("Metode" to "QRIS")
                rows.add("Status" to "Lunas")
            }
            else -> {
                rows.add("Metode" to "Kasbon")
                if (snapName.isNotBlank()) rows.add("Pelanggan" to snapName)
                rows.add("Nominal hutang" to snapTotal.toLong().toRupiah())
            }
        }
        
        val createPdfLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/pdf")
        ) { uri ->
            uri?.let {
                coroutineScope.launch {
                    try {
                        context.contentResolver.openOutputStream(it)?.use { stream ->
                            withContext(Dispatchers.IO) {
                                ReportExporter.exportReceiptToPdf(
                                    outputStream = stream,
                                    storeName = storeName,
                                    rows = rows,
                                    items = snapItems,
                                    total = snapTotal.toLong().toRupiah()
                                )
                            }
                        }
                        Toast.makeText(context, "Struk PDF berhasil disimpan!", Toast.LENGTH_LONG).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, "Gagal ekspor PDF: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        TransactionSuccessScreen(
            total = snapTotal.toLong(),
            rows = rows,
            statusBadge = if (snapMethod == "KASBON") "Belum Lunas" else null,
            onSendWhatsApp = {
                val text = buildReceiptText(rows, snapItems, snapTotal.toLong().toRupiah())
                shareReceiptToWhatsApp(context, snapPhone, text)
            },
            onSavePdf = {
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                val fileName = "Struk_${result.transactionId}_$timestamp.pdf"
                try {
                    createPdfLauncher.launch(fileName)
                } catch (_: android.content.ActivityNotFoundException) {
                    coroutineScope.launch {
                        try {
                            val path = withContext(Dispatchers.IO) {
                                com.android.posanof.util.SafeFileSaver.saveToDownloadsFallback(
                                    context = context,
                                    fileName = fileName,
                                    mimeType = "application/pdf"
                                ) { stream ->
                                    ReportExporter.exportReceiptToPdf(
                                        outputStream = stream,
                                        storeName = storeName,
                                        rows = rows,
                                        items = snapItems,
                                        total = snapTotal.toLong().toRupiah()
                                    )
                                }
                            }
                            Toast.makeText(context, "Struk PDF tersimpan di: $path", Toast.LENGTH_LONG).show()
                        } catch (err: Exception) {
                            Toast.makeText(context, "Gagal ekspor PDF: ${err.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            },
            onNewTransaction = finish,
            modifier = modifier
        )
    } else {
        CartScreen(
            items = items,
            subtotal = subtotal,
            discountPercent = discountPercent,
            discountAmount = discountAmount,
            isCustomDiscount = isCustomDiscount,
            taxEnabled = taxEnabled,
            taxPercent = taxPercent,
            taxAmount = taxAmount,
            total = total,
            cashAmount = cashAmount,
            changeAmount = changeAmount,
            method = method,
            customerName = customerName,
            customerPhone = customerPhone,
            settingsManager = settingsManager,
            isProcessing = result is CheckoutResult.Loading,
            onBack = onBack,
            onQuantityChange = viewModel::updateQuantity,
            onClearCart = viewModel::clearCart,
            onMethodChange = viewModel::updatePaymentMethod,
            onCashChange = viewModel::updateCashAmount,
            onCustomerChange = viewModel::updateCustomerInfo,
            onDiscountPercentChange = viewModel::updateTransactionDiscountPercent,
            onResetDiscount = viewModel::resetTransactionDiscount,
            onCheckout = {
                snapSubtotal = subtotal
                snapDiscountPercent = discountPercent
                snapDiscount = discountAmount
                snapTaxEnabled = taxEnabled
                snapTaxPercent = taxPercent
                snapTax = taxAmount
                snapTotal = total
                snapCash = cashAmount
                snapMethod = method.name
                snapName = customerName.trim()
                snapPhone = customerPhone.trim()
                snapTime = System.currentTimeMillis()
                snapItems = items.joinToString("\n") {
                    "${it.quantity}x ${it.product.name} - ${it.subTotal.toLong().toRupiah()}"
                }
                viewModel.checkout()
            },
            modifier = modifier
        )
    }

    if (result is CheckoutResult.Error) {
        LaunchedEffect(result.message) {
            Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
            viewModel.resetCheckoutResult()
        }
    }
}

private fun formatReceiptDate(millis: Long): String =
    SimpleDateFormat("dd MMM yyyy, HH.mm", Locale.forLanguageTag("id-ID")).format(Date(millis))

// =====================================================================
// 3 & 4. KERANJANG (Tunai / Kasbon)
// =====================================================================
@Composable
fun CartScreen(
    items: List<CartItem>,
    subtotal: Double,
    discountPercent: Int,
    discountAmount: Double,
    isCustomDiscount: Boolean,
    taxEnabled: Boolean,
    taxPercent: Double,
    taxAmount: Double,
    total: Double,
    cashAmount: Double,
    changeAmount: Double,
    method: PaymentMethod,
    customerName: String,
    customerPhone: String,
    settingsManager: SettingsManager? = null,
    isProcessing: Boolean,
    onBack: () -> Unit,
    onQuantityChange: (productId: Int, newQuantity: Int) -> Unit,
    onClearCart: () -> Unit,
    onMethodChange: (PaymentMethod) -> Unit,
    onCashChange: (Double) -> Unit,
    onCustomerChange: (name: String, phone: String) -> Unit,
    onDiscountPercentChange: (Int) -> Unit = {},
    onResetDiscount: () -> Unit = {},
    onCheckout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showDiscountDialog by remember { mutableStateOf(false) }
    val totalLong = total.toLong()
    val segmentIndex = when (method) {
        PaymentMethod.TUNAI -> 0
        PaymentMethod.QRIS -> 1
        PaymentMethod.KASBON -> 2
    }
    val onSegmentSelect: (Int) -> Unit = {
        onMethodChange(
            when (it) {
                0 -> PaymentMethod.TUNAI
                1 -> PaymentMethod.QRIS
                else -> PaymentMethod.KASBON
            }
        )
    }

    val qrisMode = settingsManager?.qrisMode?.collectAsState()?.value ?: QrisMode.DYNAMIC
    val qrisRawPayload = settingsManager?.qrisRawPayload?.collectAsState()?.value ?: ""
    val qrisStaticImagePath = settingsManager?.qrisStaticImagePath?.collectAsState()?.value ?: ""

    var overrideQrisMode by remember { mutableStateOf<QrisMode?>(null) }
    val activeQrisMode = overrideQrisMode ?: qrisMode

    val isDynamicAvailable = qrisRawPayload.isNotBlank() && QrisGenerator.isValidQrisPayload(qrisRawPayload)
    val isStaticAvailable = qrisStaticImagePath.isNotBlank() && File(qrisStaticImagePath).exists()

    Column(modifier.fillMaxSize().background(PosBackground)) {
        PosTopBar(
            title = "Keranjang",
            onBack = onBack,
            trailing = {
                if (items.isNotEmpty()) {
                    TextButton(onClick = onClearCart) {
                        Text("Kosongkan", color = PosDanger, fontSize = 12.sp)
                    }
                }
            }
        )

        if (items.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.ShoppingCart, null, tint = PosMuted, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Keranjang masih kosong", color = PosMuted, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onBack) {
                        Text("Kembali ke Kasir", color = PosPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (method) {
                    PaymentMethod.TUNAI -> {
                        // ---------- Tunai (layar 3) ----------
                        PosCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(horizontal = 12.dp)) {
                                items.forEachIndexed { index, item ->
                                    if (index > 0) HorizontalDivider(color = PosBorder)
                                    CartLineRow(item, onQuantityChange)
                                }
                            }
                        }

                        PaymentSummaryCard(
                            subtotal = subtotal,
                            discountPercent = discountPercent,
                            discountAmount = discountAmount,
                            taxEnabled = taxEnabled,
                            taxPercent = taxPercent,
                            taxAmount = taxAmount,
                            totalLong = totalLong,
                            onEditDiscount = { showDiscountDialog = true }
                        )

                        PosSegmented(listOf("Tunai", "QRIS", "Kasbon"), segmentIndex, onSegmentSelect)

                        PosTextField(
                            label = "Uang diterima",
                            value = if (cashAmount == 0.0) "" else cashAmount.toLong().toString(),
                            onValueChange = { onCashChange(it.filter(Char::isDigit).toDoubleOrNull() ?: 0.0) },
                            placeholder = "Rp 0",
                            keyboardType = KeyboardType.Number
                        )

                        // Uang pas + 2 nominal terdekat yang cukup untuk membayar
                        val suggestions = listOf(20_000L, 50_000L, 100_000L, 200_000L)
                            .filter { it >= totalLong }
                            .take(2)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QuickCashChip("Uang pas", Modifier.weight(1f)) { onCashChange(total) }
                            suggestions.forEach { nominal ->
                                QuickCashChip(
                                    nominal.toRupiah().removePrefix("Rp "),
                                    Modifier.weight(1f)
                                ) { onCashChange(nominal.toDouble()) }
                            }
                        }

                        val shortfall = total - cashAmount
                        val isShort = cashAmount > 0.0 && shortfall > 0.0
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isShort) Color(0xFFFDE8E6) else PosSoft,
                                    RoundedCornerShape(10.dp)
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (isShort) "Kurang" else "Kembalian",
                                modifier = Modifier.weight(1f),
                                color = PosInk,
                                fontSize = 13.sp
                            )
                            Text(
                                (if (isShort) shortfall else changeAmount).toLong().toRupiah(),
                                color = if (isShort) PosDanger else PosPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                    }

                    PaymentMethod.QRIS -> {
                        // ---------- QRIS ----------
                        PaymentSummaryCard(
                            subtotal = subtotal,
                            discountPercent = discountPercent,
                            discountAmount = discountAmount,
                            taxEnabled = taxEnabled,
                            taxPercent = taxPercent,
                            taxAmount = taxAmount,
                            totalLong = totalLong,
                            onEditDiscount = { showDiscountDialog = true }
                        )

                        PosSegmented(listOf("Tunai", "QRIS", "Kasbon"), segmentIndex, onSegmentSelect)

                        if (isDynamicAvailable && isStaticAvailable) {
                            PosSegmented(
                                options = listOf("QRIS Dinamis", "QRIS Statis"),
                                selectedIndex = if (activeQrisMode == QrisMode.DYNAMIC) 0 else 1,
                                onSelect = { overrideQrisMode = if (it == 0) QrisMode.DYNAMIC else QrisMode.STATIC }
                            )
                        }

                        if (activeQrisMode == QrisMode.DYNAMIC && isDynamicAvailable) {
                            val dynamicPayload = remember(qrisRawPayload, totalLong) {
                                QrisGenerator.generateDynamicQris(qrisRawPayload, totalLong)
                            }
                            val merchantName = remember(qrisRawPayload) {
                                QrisGenerator.extractMerchantName(qrisRawPayload) ?: "Toko UMKM"
                            }
                            val qrBitmap = remember(dynamicPayload) {
                                try { QrisGenerator.generateQrBitmap(dynamicPayload, 512) } catch (_: Exception) { null }
                            }

                            PosCard(Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(merchantName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PosInk)
                                        PosBadge("Nominal otomatis")
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    if (qrBitmap != null) {
                                        Image(
                                            bitmap = qrBitmap.asImageBitmap(),
                                            contentDescription = "QRIS Code",
                                            modifier = Modifier.size(200.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Text(totalLong.toRupiah(), fontWeight = FontWeight.Bold, fontSize = 20.sp, color = PosPrimary)
                                }
                            }
                        } else if (activeQrisMode == QrisMode.STATIC && isStaticAvailable) {
                            val staticBitmap = remember(qrisStaticImagePath) {
                                BitmapFactory.decodeFile(qrisStaticImagePath)
                            }

                            PosCard(Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (staticBitmap != null) {
                                        Image(
                                            bitmap = staticBitmap.asImageBitmap(),
                                            contentDescription = "QRIS Statis",
                                            modifier = Modifier.size(200.dp).clip(RoundedCornerShape(8.dp))
                                        )
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Text(totalLong.toRupiah(), fontWeight = FontWeight.Bold, fontSize = 20.sp, color = PosPrimary)
                                    Spacer(Modifier.height(4.dp))
                                    Text("Pembeli mengetik nominal manual", fontSize = 11.sp, color = PosMuted)
                                }
                            }
                        } else {
                            PosWarningBox("QRIS toko belum diatur di menu Admin -> Pengaturan. Anda tetap bisa menggunakan papan QRIS fisik.")
                        }
                    }

                    PaymentMethod.KASBON -> {
                        // ---------- Kasbon (layar 4) ----------
                        PaymentSummaryCard(
                            subtotal = subtotal,
                            discountPercent = discountPercent,
                            discountAmount = discountAmount,
                            taxEnabled = taxEnabled,
                            taxPercent = taxPercent,
                            taxAmount = taxAmount,
                            totalLong = totalLong,
                            headerTitle = "${items.size} produk · ${items.sumOf { it.quantity }} item",
                            headerSubtitle = "Rincian tagihan",
                            onEditDiscount = { showDiscountDialog = true }
                        )

                        PosSegmented(listOf("Tunai", "QRIS", "Kasbon"), segmentIndex, onSegmentSelect)

                        PosTextField(
                            label = "Nama pelanggan",
                            value = customerName,
                            onValueChange = { onCustomerChange(it, customerPhone) },
                            placeholder = "Contoh: Bu Ratna"
                        )
                        PosTextField(
                            label = "No. HP / WhatsApp (opsional)",
                            value = customerPhone,
                            onValueChange = { onCustomerChange(customerName, it) },
                            placeholder = "0812 3456 7890",
                            keyboardType = KeyboardType.Phone
                        )
                        // Hutang dicatat sebesar total belanja (sesuai logika checkout yang ada)
                        ReadOnlyField("Nominal hutang", totalLong.toRupiah())

                        PosWarningBox("Dicatat sebagai piutang pelanggan.\nStok otomatis berkurang setelah disimpan.")
                    }
                }
                Spacer(Modifier.height(4.dp))
            }

            Box(Modifier.padding(16.dp)) {
                when (method) {
                    PaymentMethod.TUNAI -> {
                        PosPrimaryButton(
                            text = if (isProcessing) "Memproses..." else "Bayar ${totalLong.toRupiah()}",
                            onClick = onCheckout,
                            enabled = cashAmount >= total && !isProcessing
                        )
                    }
                    PaymentMethod.QRIS -> {
                        PosPrimaryButton(
                            text = if (isProcessing) "Memproses..." else "Konfirmasi Bayar QRIS ${totalLong.toRupiah()}",
                            onClick = onCheckout,
                            enabled = !isProcessing
                        )
                    }
                    PaymentMethod.KASBON -> {
                        PosPrimaryButton(
                            text = if (isProcessing) "Memproses..." else "Simpan Kasbon",
                            onClick = onCheckout,
                            enabled = customerName.isNotBlank() && !isProcessing
                        )
                    }
                }
            }
        }
    }

    if (showDiscountDialog) {
        var inputText by remember(discountPercent) { mutableStateOf(discountPercent.toString()) }
        AlertDialog(
            onDismissRequest = { showDiscountDialog = false },
            title = { Text("Diskon Transaksi (%)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PosTextField(
                        label = "Persentase diskon (0 - 100)",
                        value = inputText,
                        onValueChange = { inputText = it.filter(Char::isDigit).take(3) },
                        placeholder = "0",
                        keyboardType = KeyboardType.Number
                    )
                    if (isCustomDiscount) {
                        TextButton(
                            onClick = {
                                onResetDiscount()
                                showDiscountDialog = false
                            },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Gunakan diskon default", color = PosPrimary, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = inputText.toIntOrNull()
                        if (parsed != null && parsed in 0..100) {
                            onDiscountPercentChange(parsed)
                            showDiscountDialog = false
                        } else {
                            Toast.makeText(context, "Masukkan diskon antara 0 - 100%", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Terapkan", color = PosPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscountDialog = false }) {
                    Text("Batal", color = PosMuted)
                }
            }
        )
    }
}

@Composable
private fun PaymentSummaryCard(
    subtotal: Double,
    discountPercent: Int,
    discountAmount: Double,
    taxEnabled: Boolean,
    taxPercent: Double,
    taxAmount: Double,
    totalLong: Long,
    onEditDiscount: () -> Unit,
    headerTitle: String? = null,
    headerSubtitle: String? = null
) {
    val discountLabel = if (discountPercent > 0) "Diskon ($discountPercent%)" else "Diskon"
    val discountText = if (discountAmount > 0.0) {
        "-${discountAmount.toLong().toRupiah()}"
    } else {
        0L.toRupiah()
    }
    val taxLabel = if (taxEnabled) {
        "PPN (${SettingsManager.formatPercent(taxPercent)})"
    } else {
        "PPN (Nonaktif)"
    }

    PosCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (headerTitle != null) {
                Text(headerTitle, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = PosInk)
                if (headerSubtitle != null) {
                    Text(headerSubtitle, fontSize = 11.sp, color = PosMuted)
                }
                HorizontalDivider(color = PosBorder, modifier = Modifier.padding(vertical = 2.dp))
            }
            SummaryRow("Subtotal", subtotal.toLong().toRupiah())
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(discountLabel, fontSize = 12.sp, color = PosMuted)
                    Text(
                        text = "Ubah",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PosPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(PosSoft)
                            .clickable(onClick = onEditDiscount)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    discountText,
                    fontSize = 12.sp,
                    fontWeight = if (discountAmount > 0.0) FontWeight.Medium else FontWeight.Normal,
                    color = if (discountAmount > 0.0) PosPrimary else PosInk
                )
            }
            SummaryRow(taxLabel, taxAmount.toLong().toRupiah())
            HorizontalDivider(color = PosBorder, modifier = Modifier.padding(vertical = 4.dp))
            SummaryRow("Total", totalLong.toRupiah(), bold = true)
        }
    }
}

@Composable
private fun CartLineRow(item: CartItem, onQuantityChange: (Int, Int) -> Unit) {
    val product = item.product
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                product.name,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = PosInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${product.price.toLong().toRupiah()} / pcs",
                fontSize = 11.sp,
                color = PosMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        StepButton(Icons.Default.Remove, filled = false, enabled = true) {
            onQuantityChange(product.id, item.quantity - 1) // 0 = hapus dari keranjang
        }
        Text(
            "${item.quantity}",
            Modifier.widthIn(min = 28.dp),
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            maxLines = 1,
            softWrap = false
        )
        StepButton(Icons.Default.Add, filled = true, enabled = item.quantity < product.stock) {
            onQuantityChange(product.id, item.quantity + 1)
        }
        Text(
            item.subTotal.toLong().toRupiah().removePrefix("Rp "),
            Modifier.widthIn(min = 64.dp).padding(start = 6.dp),
            textAlign = TextAlign.End,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun StepButton(icon: ImageVector, filled: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        Modifier
            .size(26.dp)
            .clip(shape)
            .background(if (filled) PosSoft else Color.White)
            .border(1.dp, PosBorder, shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon, null,
            tint = if (enabled) PosPrimary else PosMuted.copy(alpha = 0.4f),
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun SummaryRow(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth()) {
        Text(
            label,
            Modifier.weight(1f),
            fontSize = if (bold) 14.sp else 12.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (bold) PosInk else PosMuted
        )
        Text(
            value,
            fontSize = if (bold) 14.sp else 12.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = PosInk
        )
    }
}

@Composable
private fun QuickCashChip(label: String, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .clip(shape)
            .background(Color.White)
            .border(1.dp, PosBorder, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = PosInk)
    }
}

@Composable
private fun ReadOnlyField(label: String, value: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, fontSize = 11.sp, color = PosPrimary, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(PosSoft.copy(alpha = 0.5f))
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(value, fontSize = 14.sp, color = PosInk)
        }
    }
}

// =====================================================================
// PREVIEW (data seperti Figma)
// =====================================================================
@Preview(showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun CartScreenPreview() {
    val items = listOf(
        CartItem(ProductEntity(id = 1, name = "Teh Botol 450ml", price = 4_000.0, stock = 48), 2),
        CartItem(ProductEntity(id = 2, name = "Mie Instan Goreng", price = 3_500.0, stock = 120), 5),
        CartItem(ProductEntity(id = 3, name = "Kopi Sachet", price = 2_000.0, stock = 6), 3)
    )
    val subtotal = items.sumOf { it.subTotal }
    val previewSummary = TransactionPriceCalculator.calculate(
        subtotal = subtotal,
        discountPercent = 10,
        taxEnabled = true,
        taxPercent = SettingsManager.DEFAULT_TAX_PERCENT
    )
    var method by remember { mutableStateOf(PaymentMethod.TUNAI) }
    var cash by remember { mutableStateOf(50_000.0) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }

    CartScreen(
        items = items,
        subtotal = previewSummary.subtotal,
        discountPercent = previewSummary.discountPercent,
        discountAmount = previewSummary.discountAmount,
        isCustomDiscount = false,
        taxEnabled = previewSummary.taxEnabled,
        taxPercent = previewSummary.taxPercent,
        taxAmount = previewSummary.taxAmount,
        total = previewSummary.totalAmount,
        cashAmount = cash,
        changeAmount = if (cash >= previewSummary.totalAmount) cash - previewSummary.totalAmount else 0.0,
        method = method,
        customerName = name,
        customerPhone = phone,
        isProcessing = false,
        onBack = {},
        onQuantityChange = { _, _ -> },
        onClearCart = {},
        onMethodChange = { method = it },
        onCashChange = { cash = it },
        onCustomerChange = { n, p -> name = n; phone = p },
        onCheckout = {}
    )
}