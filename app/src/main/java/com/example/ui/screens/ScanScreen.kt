package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.StampRequest
import com.example.data.StampRequestStatus
import com.example.data.StoreSettings
import com.example.data.WhatsappHelper
import com.example.ui.UiState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ScanScreen(
    storeSettings: StoreSettings,
    lastWhatsapp: String,
    lastCustomerName: String,
    activeCustomer: Customer?,
    customerCardsState: UiState<List<Customer>>,
    customerRequestsState: UiState<List<StampRequest>>,
    isSubmitting: Boolean,
    onSubmitNewRegister: (name: String, whatsapp: String) -> Unit,
    onSubmitAddStamp: (Customer) -> Unit,
    onSwitchProfile: () -> Unit,
    onOpenStickerCard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val requests = (customerRequestsState as? UiState.Success)?.data.orEmpty()
    val pendingRequest = requests.firstOrNull { it.status == StampRequestStatus.PENDING }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Store Hero Header
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = storeSettings.shopName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Scan QR Stand • Kumpulkan 10 Cap untuk ${storeSettings.rewardName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }

            if (customerCardsState is UiState.Error) {
                ErrorNoticeCard(message = customerCardsState.message)
            }

            if (customerCardsState is UiState.Loading) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                        Text("Memeriksa kartu loyalitas Anda...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else if (activeCustomer != null) {
                ReturningCustomerScanCard(
                    customer = activeCustomer,
                    pendingRequest = pendingRequest,
                    isSubmitting = isSubmitting,
                    onSubmitAddStamp = { onSubmitAddStamp(activeCustomer) },
                    onOpenStickerCard = onOpenStickerCard,
                    onSwitchProfile = onSwitchProfile
                )
            } else if (pendingRequest != null && lastWhatsapp.isNotBlank()) {
                PendingRegistrationCard(
                    request = pendingRequest,
                    onSwitchProfile = onSwitchProfile
                )
            } else {
                NewCustomerRegistrationCard(
                    initialName = lastCustomerName,
                    initialWhatsapp = lastWhatsapp,
                    isSubmitting = isSubmitting,
                    onSubmitNewRegister = onSubmitNewRegister
                )
            }

            // Recent requests history for this user
            if (requests.isNotEmpty()) {
                Text(
                    text = "Status Pengajuan Terbaru",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                requests.take(5).forEach { req ->
                    RequestStatusRow(req)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ReturningCustomerScanCard(
    customer: Customer,
    pendingRequest: StampRequest?,
    isSubmitting: Boolean,
    onSubmitAddStamp: () -> Unit,
    onOpenStickerCard: () -> Unit,
    onSwitchProfile: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pelanggan Terdaftar",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Halo, ${customer.name}!",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "WA: ${customer.whatsapp}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "${customer.currentStamps}/${Customer.MAX_STAMPS}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (customer.currentStamps.toFloat() / Customer.MAX_STAMPS).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            if (pendingRequest != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HourglassTop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Pengajuan +1 Cap Anda sedang menunggu persetujuan penjual.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            Button(
                onClick = onSubmitAddStamp,
                enabled = !isSubmitting && pendingRequest == null && !customer.isRewardReady,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("request_add_stamp_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Rounded.AddCircle, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = when {
                            customer.isRewardReady -> "Kartu Penuh 10/10 — Klaim Hadiah!"
                            pendingRequest != null -> "Menunggu Verifikasi Penjual"
                            else -> "Ajukan +1 Cap"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenStickerCard,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_card_from_scan_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.CreditCard, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Kartu Stiker")
                }

                TextButton(
                    onClick = onSwitchProfile,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("switch_wa_button")
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Ganti WA")
                }
            }
        }
    }
}

@Composable
private fun PendingRegistrationCard(
    request: StampRequest,
    onSwitchProfile: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.HourglassTop,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Menunggu Verifikasi Pendaftaran",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "${request.customerName} (${request.customerWhatsapp})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
            Text(
                text = "Permintaan daftar baru & +1 cap pertama sudah masuk ke kasir. Kartu stiker akan aktif otomatis begitu penjual menyetujui.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            TextButton(
                onClick = onSwitchProfile,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Gunakan Nomor WA Lain")
            }
        }
    }
}

@Composable
private fun NewCustomerRegistrationCard(
    initialName: String,
    initialWhatsapp: String,
    isSubmitting: Boolean,
    onSubmitNewRegister: (name: String, whatsapp: String) -> Unit
) {
    var name by rememberSaveable(initialName) { mutableStateOf(initialName) }
    var whatsapp by rememberSaveable(initialWhatsapp) { mutableStateOf(initialWhatsapp) }
    val normalizedPreview = WhatsappHelper.normalizeWhatsapp(whatsapp)
    val isWaValid = WhatsappHelper.isValidWhatsapp(normalizedPreview)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PersonAdd,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Pelanggan Baru",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "Isi nama dan nomor WhatsApp Anda sekali saja. Pada scan berikutnya nomor Anda akan dikenali otomatis.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 80) name = it },
                label = { Text("Nama Lengkap") },
                placeholder = { Text("Contoh: Budi Santoso") },
                leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_name_input"),
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = whatsapp,
                onValueChange = { whatsapp = it.filter { ch -> ch.isDigit() || ch == '+' } },
                label = { Text("Nomor WhatsApp (628xxx)") },
                placeholder = { Text("08123456789 atau 628123456789") },
                leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null) },
                supportingText = {
                    if (whatsapp.isNotBlank()) {
                        Text(
                            text = if (isWaValid) "Format tersimpan: $normalizedPreview" else "Gunakan minimal 9 digit (contoh: 08123456789)",
                            color = if (isWaValid) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_wa_input"),
                shape = RoundedCornerShape(14.dp)
            )

            Button(
                onClick = { onSubmitNewRegister(name, whatsapp) },
                enabled = !isSubmitting && name.trim().isNotEmpty() && isWaValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("submit_new_register_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "Daftar & Ajukan +1 Cap",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun RequestStatusRow(request: StampRequest) {
    val formatter = SimpleDateFormat("dd MMM, HH:mm", Locale.forLanguageTag("id-ID"))
    val timeText = request.createdAt?.toDate()?.let { formatter.format(it) } ?: "Baru saja"
    val (bg, fg, icon) = when (request.status) {
        StampRequestStatus.APPROVED -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Rounded.CheckCircle
        )
        StampRequestStatus.REJECTED -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Rounded.HourglassTop
        )
        StampRequestStatus.PENDING -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.Rounded.HourglassTop
        )
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = fg)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${request.requestType.label} • ${request.customerName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${request.customerWhatsapp} • $timeText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(color = bg, shape = RoundedCornerShape(10.dp)) {
                Text(
                    text = request.status.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = fg,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun ErrorNoticeCard(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(14.dp)
        )
    }
}
