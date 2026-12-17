package com.example.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApprovalReceipt
import com.example.data.Customer
import com.example.data.StampLog
import com.example.data.StampRequest
import com.example.data.StampRequestType
import com.example.data.StoreSettings
import com.example.data.WhatsappHelper
import com.example.ui.UiState
import com.example.util.ImageExportHelper
import com.example.util.QrCodeGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun AdminScreen(
    isAdminUnlocked: Boolean,
    isFirestoreAdmin: Boolean?,
    storeSettings: StoreSettings,
    pendingRequestsState: UiState<List<StampRequest>>,
    allCustomersState: UiState<List<Customer>>,
    allLogsState: UiState<List<StampLog>>,
    latestReceipt: ApprovalReceipt?,
    isSubmitting: Boolean,
    onUnlockWithPin: (String) -> Boolean,
    onLockAdmin: () -> Unit,
    onUpdatePin: (String) -> Unit,
    onApproveRequest: (StampRequest) -> Unit,
    onRejectRequest: (StampRequest) -> Unit,
    onClaimReward: (Customer) -> Unit,
    onSaveStoreSettings: (shopName: String, rewardName: String, sellerWa: String, portalUrl: String) -> Unit,
    onDismissReceipt: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        if (!isAdminUnlocked) {
            SellerPinGate(
                onUnlockWithPin = onUnlockWithPin,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(20.dp)
                    .widthIn(max = 440.dp)
            )
            return@Box
        }

        var selectedSubTab by rememberSaveable { mutableIntStateOf(0) }
        val pendingCount = (pendingRequestsState as? UiState.Success)?.data?.size ?: 0
        val subTabs = listOf(
            "Antrean ($pendingCount)",
            "Pelanggan",
            "QR Stand",
            "Pengaturan"
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
        ) {
            // Admin Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Dashboard Penjual",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = storeSettings.shopName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = onLockAdmin,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("lock_admin_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Kunci")
                }
            }

            if (isFirestoreAdmin == false) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Akun Google Anda bukan admin toko di Firestore (hanya akun admin terdaftar yang dapat menyetujui cap dan membaca daftar pelanggan).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            ScrollableTabRow(
                selectedTabIndex = selectedSubTab,
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                subTabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedSubTab == index,
                        onClick = { selectedSubTab = index },
                        text = { Text(title, maxLines = 1) }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (latestReceipt != null) {
                    WhatsappReceiptCard(
                        receipt = latestReceipt,
                        settings = storeSettings,
                        onDismiss = onDismissReceipt,
                        onShowMessage = onShowMessage
                    )
                }

                when (selectedSubTab) {
                    0 -> PendingRequestsTab(
                        pendingRequestsState = pendingRequestsState,
                        isSubmitting = isSubmitting,
                        onApprove = onApproveRequest,
                        onReject = onRejectRequest
                    )
                    1 -> CustomersAndLogsTab(
                        allCustomersState = allCustomersState,
                        allLogsState = allLogsState,
                        isSubmitting = isSubmitting,
                        onClaimReward = onClaimReward
                    )
                    2 -> QrStandGeneratorTab(
                        storeSettings = storeSettings,
                        onShowMessage = onShowMessage
                    )
                    3 -> StoreSettingsTab(
                        storeSettings = storeSettings,
                        isSubmitting = isSubmitting,
                        onSaveStoreSettings = onSaveStoreSettings,
                        onUpdatePin = onUpdatePin
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SellerPinGate(
    onUnlockWithPin: (String) -> Boolean,
    modifier: Modifier = Modifier
) {
    var pinInput by rememberSaveable { mutableStateOf("") }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LockOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = "Area Penjual (Kasir)",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Masukkan PIN penjual untuk menyetujui +1 cap, klaim hadiah 10 cap, dan mencetak QR Stand. (PIN default: 1234)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            OutlinedTextField(
                value = pinInput,
                onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pinInput = it },
                label = { Text("PIN Penjual") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_pin_input"),
                shape = RoundedCornerShape(14.dp)
            )

            Button(
                onClick = { onUnlockWithPin(pinInput) },
                enabled = pinInput.length >= 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("unlock_admin_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Buka Dashboard Penjual", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun WhatsappReceiptCard(
    receipt: ApprovalReceipt,
    settings: StoreSettings,
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Transaksi Berhasil Dicatat",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = "${receipt.customerName} (${receipt.customerWhatsapp}) • Cap: ${receipt.stampBefore} -> ${receipt.stampAfter}/10",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup notifikasi WhatsApp",
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val msg = WhatsappHelper.buildBuyerApprovalMessage(receipt, settings)
                        val opened = WhatsappHelper.openWhatsAppChat(context, receipt.customerWhatsapp, msg)
                        if (!opened) {
                            onShowMessage("Tidak ada aplikasi WhatsApp atau browser untuk membuka wa.me")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("send_wa_buyer_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    )
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("WA Pembeli", maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        val msg = WhatsappHelper.buildSellerArchiveMessage(receipt, settings)
                        val opened = WhatsappHelper.openWhatsAppChat(context, settings.sellerWhatsapp, msg)
                        if (!opened) {
                            onShowMessage("Nomor WA arsip penjual tidak valid atau aplikasi tidak tersedia")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("send_wa_seller_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Arsip WA Penjual", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun PendingRequestsTab(
    pendingRequestsState: UiState<List<StampRequest>>,
    isSubmitting: Boolean,
    onApprove: (StampRequest) -> Unit,
    onReject: (StampRequest) -> Unit
) {
    when (pendingRequestsState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            ErrorNoticeCard(message = pendingRequestsState.message)
        }
        is UiState.Success -> {
            val list = pendingRequestsState.data
            if (list.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Belum Ada Antrean Pending",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Permintaan +1 cap dan pendaftaran pelanggan baru akan muncul di sini secara real-time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                list.forEach { request ->
                    PendingRequestCard(
                        request = request,
                        isSubmitting = isSubmitting,
                        onApprove = { onApprove(request) },
                        onReject = { onReject(request) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PendingRequestCard(
    request: StampRequest,
    isSubmitting: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val formatter = SimpleDateFormat("dd MMM, HH:mm", Locale.forLanguageTag("id-ID"))
    val timeText = request.createdAt?.toDate()?.let { formatter.format(it) } ?: "Baru saja"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.customerName,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "WA: ${request.customerWhatsapp} • $timeText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = if (request.requestType == StampRequestType.NEW_REGISTER) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = request.requestType.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (request.requestType == StampRequestType.NEW_REGISTER) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onApprove,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("approve_request_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Setujui +1 Cap")
                }

                OutlinedButton(
                    onClick = onReject,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("reject_request_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Tolak")
                }
            }
        }
    }
}

@Composable
private fun CustomersAndLogsTab(
    allCustomersState: UiState<List<Customer>>,
    allLogsState: UiState<List<StampLog>>,
    isSubmitting: Boolean,
    onClaimReward: (Customer) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }

    OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        label = { Text("Cari nama atau nomor WA") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("search_customer_input"),
        shape = RoundedCornerShape(14.dp)
    )

    when (allCustomersState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> ErrorNoticeCard(allCustomersState.message)
        is UiState.Success -> {
            val filtered = allCustomersState.data.filter {
                searchQuery.isBlank() ||
                    it.name.contains(searchQuery, ignoreCase = true) ||
                    it.whatsapp.contains(searchQuery, ignoreCase = true)
            }
            if (filtered.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.People, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Belum ada data pelanggan yang cocok.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                filtered.forEach { customer ->
                    CustomerAdminCard(
                        customer = customer,
                        isSubmitting = isSubmitting,
                        onClaimReward = { onClaimReward(customer) }
                    )
                }
            }
        }
    }

    val logs = (allLogsState as? UiState.Success)?.data.orEmpty()
    if (logs.isNotEmpty()) {
        Text(
            text = "Log Aktivitas Stempel Terbaru",
            style = MaterialTheme.typography.titleMedium
        )
        logs.take(15).forEach { log ->
            StampLogRow(log)
        }
    }
}

@Composable
private fun CustomerAdminCard(
    customer: Customer,
    isSubmitting: Boolean,
    onClaimReward: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(customer.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${customer.whatsapp} • Total: ${customer.totalLifetimeStamps} cap • Klaim: ${customer.redeemedRewards}x",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = if (customer.isRewardReady) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "${customer.currentStamps}/${Customer.MAX_STAMPS}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (customer.isRewardReady) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (customer.currentStamps.toFloat() / Customer.MAX_STAMPS).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = if (customer.isRewardReady) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            if (customer.isRewardReady) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Gratis Paket Menu — Siap Diklaim!",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }

                Button(
                    onClick = onClaimReward,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("claim_reward_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    )
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Klaim Hadiah & Reset ke 0/10")
                }
            }
        }
    }
}

@Composable
private fun QrStandGeneratorTab(
    storeSettings: StoreSettings,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var qrTargetUrl by rememberSaveable(storeSettings.portalUrl) {
        mutableStateOf(storeSettings.portalUrl.ifBlank { "stempelku://scan" })
    }
    var posterBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(qrTargetUrl, storeSettings) {
        if (qrTargetUrl.isNotBlank()) {
            posterBitmap = withContext(Dispatchers.Default) {
                QrCodeGenerator.generatePrintableStandPoster(qrTargetUrl, storeSettings)
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Generator QR Code Stand Kasir", style = MaterialTheme.typography.titleLarge)
            }
            Text(
                text = "Cetak dan tempel poster QR ini di meja kasir agar pembeli dapat langsung scan untuk mendaftar atau mengajukan +1 cap.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = qrTargetUrl,
                onValueChange = { qrTargetUrl = it },
                label = { Text("Tautan Tujuan QR Code") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("qr_target_url_input"),
                shape = RoundedCornerShape(14.dp)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = qrTargetUrl == "stempelku://scan",
                    onClick = { qrTargetUrl = "stempelku://scan" },
                    label = { Text("Deep Link Aplikasi") }
                )
                FilterChip(
                    selected = qrTargetUrl.startsWith("https://"),
                    onClick = { qrTargetUrl = "https://stempelku.app/scan" },
                    label = { Text("Contoh Web URL") }
                )
            }

            posterBitmap?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = stringResource(R.string.cd_qr_stand_poster),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1080f / 1440f)
                        .clip(RoundedCornerShape(18.dp)),
                    contentScale = ContentScale.Fit
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val bmp = posterBitmap ?: return@OutlinedButton
                        ImageExportHelper.saveBitmapToGallery(
                            context = context,
                            bitmap = bmp,
                            fileNamePrefix = "qr_stand_stempelku"
                        ).onSuccess { msg -> onShowMessage(msg) }
                            .onFailure { err -> onShowMessage(err.localizedMessage ?: "Gagal menyimpan poster QR") }
                    },
                    enabled = posterBitmap != null,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_qr_poster_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Simpan Poster")
                }

                Button(
                    onClick = {
                        val bmp = posterBitmap ?: return@Button
                        ImageExportHelper.shareBitmap(
                            context = context,
                            bitmap = bmp,
                            fileNamePrefix = "qr_stand_stempelku",
                            chooserTitle = "Cetak / Bagikan Poster QR"
                        ).onFailure { err -> onShowMessage(err.localizedMessage ?: "Gagal membagikan poster QR") }
                    },
                    enabled = posterBitmap != null,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("share_qr_poster_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Cetak / Share")
                }
            }
        }
    }
}

@Composable
private fun StoreSettingsTab(
    storeSettings: StoreSettings,
    isSubmitting: Boolean,
    onSaveStoreSettings: (shopName: String, rewardName: String, sellerWa: String, portalUrl: String) -> Unit,
    onUpdatePin: (String) -> Unit
) {
    var shopName by rememberSaveable(storeSettings.shopName) { mutableStateOf(storeSettings.shopName) }
    var rewardName by rememberSaveable(storeSettings.rewardName) { mutableStateOf(storeSettings.rewardName) }
    var sellerWa by rememberSaveable(storeSettings.sellerWhatsapp) { mutableStateOf(storeSettings.sellerWhatsapp) }
    var portalUrl by rememberSaveable(storeSettings.portalUrl) { mutableStateOf(storeSettings.portalUrl) }
    var newPin by rememberSaveable { mutableStateOf("") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Profil Toko & WhatsApp Arsip", style = MaterialTheme.typography.titleLarge)
            }

            OutlinedTextField(
                value = shopName,
                onValueChange = { if (it.length <= 80) shopName = it },
                label = { Text("Nama Kedai / Toko") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = rewardName,
                onValueChange = { if (it.length <= 100) rewardName = it },
                label = { Text("Hadiah 10 Cap") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = sellerWa,
                onValueChange = { sellerWa = it.filter { ch -> ch.isDigit() || ch == '+' } },
                label = { Text("Nomor WA Penjual (Arsip)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = portalUrl,
                onValueChange = { if (it.length <= 200) portalUrl = it },
                label = { Text("URL Dasar Kartu & QR") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            Button(
                onClick = { onSaveStoreSettings(shopName, rewardName, sellerWa, portalUrl) },
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_store_settings_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Simpan Pengaturan Toko")
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Ubah PIN Penjual", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = newPin,
                onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) newPin = it },
                label = { Text("PIN Baru (4–8 digit)") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            OutlinedButton(
                onClick = {
                    onUpdatePin(newPin)
                    newPin = ""
                },
                enabled = newPin.length >= 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Perbarui PIN")
            }
        }
    }
}
