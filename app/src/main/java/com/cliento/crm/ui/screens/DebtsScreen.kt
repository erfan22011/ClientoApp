package com.cliento.crm.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cliento.crm.core.util.CurrencyFormatter
import com.cliento.crm.core.util.DigitUtils
import com.cliento.crm.core.util.PhoneNormalizer
import com.cliento.crm.data.local.CustomerWithRelations
import com.cliento.crm.data.preferences.CurrencyUnit
import com.cliento.crm.ui.i18n.LocalStrings

private val DebtRed = Color(0xFFDC2626)
private val DebtRedDark = Color(0xFFB91C1C)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DebtsScreen(
    debtCustomers: List<CustomerWithRelations>,
    activeCustomers: List<CustomerWithRelations>,
    currency: CurrencyUnit,
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onSaveDebt: (customerId: Long, amount: Long, note: String, subscriptions: List<String>) -> Unit,
    onClearDebt: (Long) -> Unit,
    onSendReminderSms: (CustomerWithRelations) -> Unit
) {
    val s = LocalStrings.current
    var showAddDialog by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerWithRelations?>(null) }

    val totalDebtAmount = remember(debtCustomers) {
        debtCustomers.sumOf { it.customer.debtAmount.coerceAtLeast(0L) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (s.isPersian) "مدیریت بدهی‌ها" else "Debts & Payments",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (s.isPersian) {
                                "${DigitUtils.toAsciiDigits(debtCustomers.size.toString())} نفر • مجموع: ${CurrencyFormatter.format(totalDebtAmount, currency, true)}"
                            } else {
                                "${debtCustomers.size} unpaid • Total: ${CurrencyFormatter.format(totalDebtAmount, currency, false)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (debtCustomers.isNotEmpty()) DebtRed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.back)
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingCustomer = null
                    showAddDialog = true
                },
                containerColor = DebtRed,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = {
                    Text(
                        text = if (s.isPersian) "افزودن بدهی" else "Add Debt",
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    ) { innerPadding ->
        if (debtCustomers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(DebtRed.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Text(
                        text = if (s.isPersian) "هیچ بدهی پرداخت‌نشده‌ای ثبت نشده است" else "No unpaid debts recorded",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (s.isPersian) {
                            "برای ثبت بدهی جدید، مشتری را انتخاب کرده و مبلغ، یادداشت و اشتراک‌های مربوطه را مشخص کنید."
                        } else {
                            "Tap Add Debt to select a customer, choose subscriptions, and record an unpaid amount."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = {
                            editingCustomer = null
                            showAddDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DebtRed),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (s.isPersian) "افزودن بدهی" else "Add Debt")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Summary strip
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = DebtRed.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, DebtRed.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.Payments,
                                    contentDescription = null,
                                    tint = DebtRed,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (s.isPersian) "جمع کل بدهی‌ها" else "Total Unpaid",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = DebtRedDark,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = CurrencyFormatter.format(totalDebtAmount, currency, s.isPersian),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = DebtRed
                            )
                        }
                    }
                }

                items(debtCustomers, key = { "debt_${it.customer.id}" }) { item ->
                    val c = item.customer
                    val subsLabel = item.debtSubscriptionsLabel()
                    val selectedSubs = item.selectedDebtSubscriptions

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = DebtRed.copy(alpha = 0.045f)),
                        border = BorderStroke(1.4.dp, DebtRed.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDetail(c.id) }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Header row: Red warning + "کاربر X پرداخت انجام نشده"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(DebtRed.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = DebtRed,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (s.isPersian) {
                                            "کاربر $subsLabel پرداخت انجام نشده"
                                        } else {
                                            "User $subsLabel — Unpaid"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = DebtRed
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (c.fullName.isNotBlank()) {
                                            Text(
                                                text = c.fullName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Text(
                                                text = PhoneNormalizer.formatForDisplay(c.phoneNumber),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        editingCustomer = item
                                        showAddDialog = true
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = s.edit,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // Selected subscription pills (when multi-subscription customer)
                            if (item.allSubscriptions.size > 1) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    selectedSubs.forEach { sub ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = DebtRed.copy(alpha = 0.12f)
                                        ) {
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = DebtRedDark,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Amount & Note
                            if (c.debtAmount > 0L || c.debtNote.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, DebtRed.copy(alpha = 0.2f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        if (c.debtAmount > 0L) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = if (s.isPersian) "مبلغ بدهی:" else "Debt Amount:",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = CurrencyFormatter.format(c.debtAmount, currency, s.isPersian),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = DebtRed
                                                )
                                            }
                                        }
                                        if (c.debtNote.isNotBlank()) {
                                            Text(
                                                text = c.debtNote,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            // Action Buttons: Reminder SMS + Mark Paid
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onSendReminderSms(item) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = DebtRed,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                ) {
                                    Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (s.isPersian) "پیامک یادآوری" else "Reminder SMS",
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onClearDebt(c.id) },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier.height(42.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (s.isPersian) "تسویه شد" else "Paid",
                                        color = MaterialTheme.colorScheme.secondary,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }

    if (showAddDialog) {
        AddOrEditDebtDialog(
            initialCustomer = editingCustomer,
            activeCustomers = activeCustomers,
            currency = currency,
            onDismiss = {
                showAddDialog = false
                editingCustomer = null
            },
            onSave = { customerId, amount, note, selectedSubs ->
                onSaveDebt(customerId, amount, note, selectedSubs)
                showAddDialog = false
                editingCustomer = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddOrEditDebtDialog(
    initialCustomer: CustomerWithRelations?,
    activeCustomers: List<CustomerWithRelations>,
    currency: CurrencyUnit,
    onDismiss: () -> Unit,
    onSave: (customerId: Long, amount: Long, note: String, subscriptions: List<String>) -> Unit
) {
    val s = LocalStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCustomer by remember { mutableStateOf<CustomerWithRelations?>(initialCustomer) }
    var selectedSubs by remember(selectedCustomer?.customer?.id) {
        mutableStateOf(
            if (selectedCustomer != null) {
                if (selectedCustomer!!.customer.hasDebt && selectedCustomer!!.customer.debtSubscriptions.isNotBlank()) {
                    selectedCustomer!!.selectedDebtSubscriptions.toSet()
                } else {
                    selectedCustomer!!.allSubscriptions.toSet()
                }
            } else {
                emptySet()
            }
        )
    }
    var amountText by remember(selectedCustomer?.customer?.id) {
        mutableStateOf(
            selectedCustomer?.customer?.debtAmount?.takeIf { it > 0L }?.toString().orEmpty()
        )
    }
    var noteText by remember(selectedCustomer?.customer?.id) {
        mutableStateOf(selectedCustomer?.customer?.debtNote.orEmpty())
    }

    val filteredCandidates = remember(activeCustomers, searchQuery) {
        val raw = searchQuery.trim()
        if (raw.isEmpty()) {
            activeCustomers.take(25)
        } else {
            val norm = DigitUtils.normalizeForSearch(raw)
            val allowPhone = raw.none { it.isLetter() }
            val phoneNorm = if (allowPhone) PhoneNormalizer.normalize(raw) else ""
            activeCustomers.filter { item ->
                item.allSubscriptions.any { DigitUtils.normalizeForSearch(it).contains(norm) } ||
                    item.customer.normalizedName.contains(norm) ||
                    (phoneNorm.isNotEmpty() && item.allPhones.any { PhoneNormalizer.normalize(it).contains(phoneNorm) })
            }.take(25)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialCustomer != null) {
                    if (s.isPersian) "ویرایش بدهی" else "Edit Debt"
                } else {
                    if (s.isPersian) "افزودن بدهی جدید" else "Add New Debt"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val chosen = selectedCustomer
                if (chosen == null) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = {
                            Text(if (s.isPersian) "جستجو و انتخاب مشتری" else "Search & select customer")
                        },
                        placeholder = {
                            Text(if (s.isPersian) "نام اشتراک، نام یا شماره..." else "Subscription, name or phone...")
                        },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = s.clear)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (filteredCandidates.isEmpty()) {
                        Text(
                            text = if (s.isPersian) "مشتری مطابقی یافت نشد." else "No matching customer found.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            filteredCandidates.forEach { candidate ->
                                val title = candidate.allSubscriptions.joinToString(" • ")
                                    .ifBlank { candidate.customer.fullName.ifBlank { candidate.customer.phoneNumber } }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (candidate.customer.hasDebt) DebtRed.copy(alpha = 0.4f)
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedCustomer = candidate }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                Text(
                                                    text = PhoneNormalizer.formatForDisplay(candidate.customer.phoneNumber),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                        if (candidate.customer.hasDebt) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = DebtRed.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = if (s.isPersian) "بدهکار" else "Debt",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = DebtRed,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Selected customer card
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DebtRed.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, DebtRed.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = chosen.customer.subscriptionName.ifBlank { chosen.customer.fullName },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DebtRedDark
                                )
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = PhoneNormalizer.formatForDisplay(chosen.customer.phoneNumber),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (initialCustomer == null) {
                                TextButton(onClick = { selectedCustomer = null }) {
                                    Text(if (s.isPersian) "تغییر" else "Change")
                                }
                            }
                        }
                    }

                    // Multi-subscription selector
                    val allSubs = chosen.allSubscriptions
                    if (allSubs.size > 1) {
                        Text(
                            text = if (s.isPersian) {
                                "اشتراک‌های دارای بدهی را انتخاب کنید (یکی یا چندتا):"
                            } else {
                                "Select subscription(s) for this debt:"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            allSubs.forEach { sub ->
                                val isChecked = sub in selectedSubs
                                FilterChip(
                                    selected = isChecked,
                                    onClick = {
                                        selectedSubs = if (isChecked) {
                                            if (selectedSubs.size > 1) selectedSubs - sub else selectedSubs
                                        } else {
                                            selectedSubs + sub
                                        }
                                    },
                                    label = { Text(sub) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = DebtRed.copy(alpha = 0.16f),
                                        selectedLabelColor = DebtRedDark
                                    )
                                )
                            }
                        }
                    }

                    // Amount field (English ASCII LTR)
                    val unitLabel = if (currency == CurrencyUnit.TOMAN) s.toman else s.rial
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { input ->
                                amountText = DigitUtils.toAsciiDigits(input).filter { it.isDigit() || it == ',' }
                            },
                            label = {
                                Text(if (s.isPersian) "مبلغ بدهی ($unitLabel)" else "Debt Amount ($unitLabel)")
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Note field
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text(if (s.isPersian) "یادداشت بدهی (اختیاری)" else "Debt Note (Optional)") },
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = selectedCustomer ?: return@Button
                    val parsedAmount = CurrencyFormatter.parseAmount(amountText) ?: 0L
                    val subsToSave = if (chosen.allSubscriptions.size > 1) {
                        selectedSubs.toList().ifEmpty { chosen.allSubscriptions }
                    } else {
                        chosen.allSubscriptions
                    }
                    onSave(chosen.customer.id, parsedAmount, noteText, subsToSave)
                },
                enabled = selectedCustomer != null,
                colors = ButtonDefaults.buttonColors(containerColor = DebtRed)
            ) {
                Text(s.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
