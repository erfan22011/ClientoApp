package com.cliento.crm.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cliento.crm.core.util.CurrencyFormatter
import com.cliento.crm.core.util.DateUtils
import com.cliento.crm.core.util.PhoneNormalizer
import com.cliento.crm.data.local.CustomerWithRelations
import com.cliento.crm.data.local.PurchaseStatus
import com.cliento.crm.data.preferences.CurrencyUnit
import com.cliento.crm.data.repository.ClientoRepository
import com.cliento.crm.ui.i18n.LocalStrings
import com.cliento.crm.ui.theme.parseColorHex

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerDetailScreen(
    customerId: Long,
    repository: ClientoRepository,
    currency: CurrencyUnit,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onSendSms: (CustomerWithRelations) -> Unit,
    onDebtReminderSms: (CustomerWithRelations) -> Unit,
    onClearDebt: (Long) -> Unit,
    onMarkMessageSent: (Long, String) -> Unit,
    onSoftDelete: (Long) -> Unit,
    onRestore: (Long) -> Unit,
    onPermanentDelete: (Long) -> Unit
) {
    val s = LocalStrings.current
    val item by repository.observeCustomer(customerId).collectAsState(initial = null)
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showPermanentConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(s.customerDetails) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.back)
                    }
                },
                actions = {
                    item?.let { loaded ->
                        if (loaded.customer.isDeleted) {
                            IconButton(onClick = { onRestore(loaded.customer.id) }) {
                                Icon(Icons.Rounded.RestoreFromTrash, contentDescription = s.restore)
                            }
                            IconButton(onClick = { showPermanentConfirm = true }) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = s.deleteForever, tint = MaterialTheme.colorScheme.error)
                            }
                        } else {
                            IconButton(onClick = { onEdit(loaded.customer.id) }) {
                                Icon(Icons.Rounded.Edit, contentDescription = s.edit)
                            }
                            IconButton(onClick = { showDeleteConfirm = true }) {
                                Icon(Icons.Rounded.Delete, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        val loaded = item
        if (loaded == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text(s.empty, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }

        val c = loaded.customer
        val displayTitle = c.fullName.ifBlank { c.subscriptionName }
        val isPurchased = c.purchaseStatus == PurchaseStatus.PURCHASED
        val statusColor = if (isPurchased) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayTitle.trim().take(1).ifEmpty { "?" },
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(displayTitle, style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(4.dp))
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            PhoneNormalizer.formatForDisplay(c.phoneNumber),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (loaded.extraPhones.isNotEmpty()) {
                        loaded.extraPhones.forEach { ep ->
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    PhoneNormalizer.formatForDisplay(ep.phoneNumber),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = statusColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (isPurchased) s.purchased else s.notPurchased,
                            style = MaterialTheme.typography.labelLarge,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    if (!c.isDeleted) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onSendSms(loaded) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Sms, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.sendSms)
                            }
                            FilledTonalButton(
                                onClick = { onMarkMessageSent(c.id, "Manual log for $displayTitle") },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.markMessageSent, maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (c.hasDebt) {
                val debtRed = Color(0xFFDC2626)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.2.dp, debtRed.copy(alpha = 0.5f)),
                    colors = CardDefaults.cardColors(containerColor = debtRed.copy(alpha = 0.06f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.WarningAmber, null, tint = debtRed, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (s.isPersian) "پرداخت انجام نشده (بدهی)" else "Unpaid Payment (Debt)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = debtRed
                            )
                        }
                        if (c.debtAmount > 0L) {
                            Text(
                                text = CurrencyFormatter.format(c.debtAmount, currency, s.isPersian),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = debtRed
                            )
                        }
                        if (c.debtNote.isNotBlank()) {
                            Text(
                                text = c.debtNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!c.isDeleted) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onDebtReminderSms(loaded) },
                                    colors = ButtonDefaults.buttonColors(containerColor = debtRed),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.NotificationsActive, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (s.isPersian) "پیامک یادآوری" else "Remind", maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = { onClearDebt(c.id) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (s.isPersian) "تسویه شد" else "Mark Paid", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DetailRow(s.purchaseAmount, CurrencyFormatter.format(c.purchaseAmount, currency, s.isPersian))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DetailRow(
                        s.subscriptionName.removeSuffix(" *"),
                        loaded.allSubscriptions.joinToString(" • ").ifBlank { "—" }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DetailRow(
                        s.lastMessage,
                        DateUtils.formatDateTime(c.lastMessageAt, s.isPersian).ifBlank { s.noMessageRecorded }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DetailRow(s.createdAt, DateUtils.formatDateTime(c.createdAt, s.isPersian))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DetailRow(s.updatedAt, DateUtils.formatDateTime(c.updatedAt, s.isPersian))
                }
            }

            if (loaded.groups.isNotEmpty() || loaded.tags.isNotEmpty()) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (loaded.groups.isNotEmpty()) {
                            Text(s.groupLabel, style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                loaded.groups.forEach { g ->
                                    val color = parseColorHex(g.colorHex)
                                    Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.14f)) {
                                        Text(g.name, color = color, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                    }
                                }
                            }
                        }
                        if (loaded.tags.isNotEmpty()) {
                            Text(s.tagsLabel, style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                loaded.tags.forEach { t ->
                                    val color = parseColorHex(t.colorHex)
                                    Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.14f)) {
                                        Text(t.name, color = color, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (c.notes.isNotBlank()) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(s.notes, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        Text(c.notes, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(s.confirmDeleteTitle) },
            text = { Text(s.confirmDeleteMessage) },
            confirmButton = {
                Button(
                    onClick = {
                        onSoftDelete(customerId)
                        showDeleteConfirm = false
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(s.delete) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text(s.cancel) } }
        )
    }

    if (showPermanentConfirm) {
        AlertDialog(
            onDismissRequest = { showPermanentConfirm = false },
            title = { Text(s.deleteForever) },
            text = { Text(s.confirmPermanentDeleteMessage) },
            confirmButton = {
                Button(
                    onClick = {
                        onPermanentDelete(customerId)
                        showPermanentConfirm = false
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(s.deleteForever) }
            },
            dismissButton = { TextButton(onClick = { showPermanentConfirm = false }) { Text(s.cancel) } }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
