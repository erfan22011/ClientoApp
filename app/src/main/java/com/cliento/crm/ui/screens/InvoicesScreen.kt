package com.cliento.crm.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cliento.crm.core.util.CurrencyFormatter
import com.cliento.crm.core.util.DateUtils
import com.cliento.crm.core.util.DigitUtils
import com.cliento.crm.core.util.InvoiceImageGenerator
import com.cliento.crm.core.util.PhoneNormalizer
import com.cliento.crm.data.local.BankCardEntity
import com.cliento.crm.data.local.CustomerWithRelations
import com.cliento.crm.data.local.InvoiceEntity
import com.cliento.crm.data.preferences.CurrencyUnit
import com.cliento.crm.ui.i18n.LocalStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InvoicesScreen(
    invoices: List<InvoiceEntity>,
    bankCards: List<BankCardEntity>,
    activeCustomers: List<CustomerWithRelations>,
    currency: CurrencyUnit,
    onBack: () -> Unit,
    onSaveCard: (id: Long?, cardNumber: String, holderName: String, bankName: String, isDefault: Boolean, onResult: (Result<Long>) -> Unit) -> Unit,
    onSetDefaultCard: (Long) -> Unit,
    onDeleteCard: (BankCardEntity) -> Unit,
    onSaveInvoice: (InvoiceEntity, (Long) -> Unit) -> Unit,
    onDeleteInvoice: (InvoiceEntity) -> Unit,
    onNotify: (String) -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }

    // Create Invoice Form State
    var customerName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var selectedCardId by remember(bankCards) {
        mutableStateOf(bankCards.firstOrNull { it.isDefault }?.id ?: bankCards.firstOrNull()?.id)
    }
    var selectedThemeIndex by remember { mutableIntStateOf(0) }

    // Dialog States
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showCardDialog by remember { mutableStateOf(false) }
    var editingCard by remember { mutableStateOf<BankCardEntity?>(null) }
    var previewInvoice by remember { mutableStateOf<InvoiceEntity?>(null) }
    var isPreviewExisting by remember { mutableStateOf(false) }
    var deleteConfirmInvoice by remember { mutableStateOf<InvoiceEntity?>(null) }

    val selectedCard = bankCards.firstOrNull { it.id == selectedCardId }
        ?: bankCards.firstOrNull { it.isDefault }
        ?: bankCards.firstOrNull()
    val currencyLabel = if (currency == CurrencyUnit.TOMAN) s.toman else s.rial

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (s.isPersian) "ساخت فاکتور" else "Invoices",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.back)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = tab) {
                Tab(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    text = { Text(if (s.isPersian) "ساخت فاکتور" else "Create") }
                )
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = {
                        Text(
                            if (s.isPersian) "فاکتورها (${invoices.size})"
                            else "Saved (${invoices.size})"
                        )
                    }
                )
                Tab(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    text = {
                        Text(
                            if (s.isPersian) "کارت‌ها (${bankCards.size})"
                            else "Cards (${bankCards.size})"
                        )
                    }
                )
            }

            when (tab) {
                // ---- Tab 0: Create Invoice ----
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Customer Name (free text OR pick from list)
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = customerName,
                                    onValueChange = { customerName = it },
                                    label = {
                                        Text(if (s.isPersian) "نام مشتری / اشتراک *" else "Customer Name *")
                                    },
                                    placeholder = {
                                        Text(if (s.isPersian) "تایپ دلخواه یا انتخاب از لیست" else "Type or pick from list")
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedButton(
                                    onClick = { showCustomerPicker = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.PersonSearch, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (s.isPersian) "انتخاب از لیست مشتریان" else "Select from Customers")
                                }
                            }
                        }

                        // Description
                        item {
                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                label = {
                                    Text(if (s.isPersian) "شرح / بابت (اختیاری)" else "Description (Optional)")
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Amount (English ASCII LTR)
                        item {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                OutlinedTextField(
                                    value = amountText,
                                    onValueChange = { input ->
                                        amountText = DigitUtils.toAsciiDigits(input).filter { it.isDigit() || it == ',' }
                                    },
                                    label = {
                                        Text(if (s.isPersian) "مبلغ فاکتور ($currencyLabel) *" else "Amount ($currencyLabel) *")
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // Bank Card Selection
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (s.isPersian) "شماره کارت فاکتور *" else "Bank Card *",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(
                                    onClick = {
                                        editingCard = null
                                        showCardDialog = true
                                    }
                                ) {
                                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (s.isPersian) "افزودن کارت" else "Add Card")
                                }
                            }
                            if (bankCards.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            editingCard = null
                                            showCardDialog = true
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.CreditCard, null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = if (s.isPersian) "هنوز شماره کارتی ثبت نشده است. برای افزودن بزنید." else "No saved card yet. Tap to add one.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    bankCards.forEach { card ->
                                        val isChosen = selectedCard?.id == card.id
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isChosen) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                            border = BorderStroke(
                                                width = if (isChosen) 1.6.dp else 1.dp,
                                                color = if (isChosen) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { selectedCardId = card.id }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Rounded.CreditCard,
                                                    null,
                                                    tint = if (isChosen) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                        Text(
                                                            text = InvoiceImageGenerator.formatCardNumber(card.cardNumber),
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                    val meta = listOf(card.holderName, card.bankName).filter { it.isNotBlank() }.joinToString(" • ")
                                                    if (meta.isNotBlank()) {
                                                        Text(
                                                            text = meta,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Background Theme Selector
                        item {
                            Text(
                                text = if (s.isPersian) "قالب پس‌زمینه فاکتور" else "Invoice Background",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                InvoiceImageGenerator.themes.forEachIndexed { idx, palette ->
                                    FilterChip(
                                        selected = selectedThemeIndex == idx,
                                        onClick = { selectedThemeIndex = idx },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(palette.midColor))
                                            )
                                        },
                                        label = {
                                            Text(if (s.isPersian) palette.nameFa else palette.nameEn)
                                        }
                                    )
                                }
                            }
                        }

                        // Preview Button
                        item {
                            Button(
                                onClick = {
                                    val cleanName = customerName.trim()
                                    val parsedAmount = CurrencyFormatter.parseAmount(amountText)
                                    val card = selectedCard
                                    when {
                                        cleanName.isEmpty() -> {
                                            onNotify(if (s.isPersian) "نام مشتری را وارد یا انتخاب کنید." else "Customer name is required.")
                                        }
                                        parsedAmount == null || parsedAmount <= 0L -> {
                                            onNotify(if (s.isPersian) "مبلغ معتبر فاکتور را وارد کنید." else "Enter a valid invoice amount.")
                                        }
                                        card == null -> {
                                            onNotify(if (s.isPersian) "لطفاً ابتدا یک شماره کارت ثبت کنید." else "Please add a bank card first.")
                                            editingCard = null
                                            showCardDialog = true
                                        }
                                        else -> {
                                            val invoiceNo = "INV-${(System.currentTimeMillis() % 1_000_000L).toString().padStart(6, '0')}"
                                            previewInvoice = InvoiceEntity(
                                                invoiceNumber = invoiceNo,
                                                customerName = cleanName,
                                                description = description.trim(),
                                                amount = parsedAmount,
                                                currencyLabel = currencyLabel,
                                                cardNumber = card.cardNumber,
                                                cardHolder = card.holderName,
                                                bankName = card.bankName,
                                                themeIndex = selectedThemeIndex,
                                                createdAt = System.currentTimeMillis()
                                            )
                                            isPreviewExisting = false
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Icon(Icons.Rounded.Visibility, null, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (s.isPersian) "پیش‌نمایش و ساخت فاکتور" else "Preview & Save Invoice",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        item { Spacer(Modifier.height(24.dp)) }
                    }
                }

                // ---- Tab 1: Saved Invoices List ----
                1 -> {
                    if (invoices.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ReceiptLong,
                                    null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = if (s.isPersian) "هنوز فاکتوری ساخته نشده است." else "No invoices created yet.",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(invoices, key = { "inv_${it.id}" }) { inv ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            previewInvoice = inv
                                            isPreviewExisting = true
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    Color(
                                                        InvoiceImageGenerator.themes
                                                            .getOrElse(inv.themeIndex) { InvoiceImageGenerator.themes.first() }
                                                            .midColor
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.ReceiptLong, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = inv.customerName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "#${inv.invoiceNumber} • ${DateUtils.formatDateTime(inv.createdAt, false)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "${DigitUtils.toAsciiDigits(CurrencyFormatter.format(inv.amount, currency, s.isPersian))}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        IconButton(onClick = { deleteConfirmInvoice = inv }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(24.dp)) }
                        }
                    }
                }

                // ---- Tab 2: Bank Cards Manager ----
                2 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Button(
                                onClick = {
                                    editingCard = null
                                    showCardDialog = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (s.isPersian) "ثبت شماره کارت جدید" else "Add Bank Card")
                            }
                        }

                        if (bankCards.isEmpty()) {
                            item {
                                Text(
                                    text = if (s.isPersian) "هنوز کارتی ثبت نشده است." else "No bank cards saved.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        } else {
                            items(bankCards, key = { "card_${it.id}" }) { card ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(
                                        width = if (card.isDefault) 1.5.dp else 1.dp,
                                        color = if (card.isDefault) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Rounded.CreditCard,
                                            null,
                                            tint = if (card.isDefault) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                Text(
                                                    text = InvoiceImageGenerator.formatCardNumber(card.cardNumber),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            val meta = listOf(card.holderName, card.bankName).filter { it.isNotBlank() }.joinToString(" • ")
                                            if (meta.isNotBlank()) {
                                                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        IconButton(onClick = { onSetDefaultCard(card.id) }) {
                                            Icon(
                                                Icons.Rounded.Star,
                                                contentDescription = null,
                                                tint = if (card.isDefault) Color(0xFFF59E0B)
                                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                editingCard = card
                                                showCardDialog = true
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = s.edit, tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(onClick = { onDeleteCard(card) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ---- Customer Picker Dialog ----
    if (showCustomerPicker) {
        var search by remember { mutableStateOf("") }
        val filtered = remember(activeCustomers, search) {
            val raw = search.trim()
            if (raw.isEmpty()) activeCustomers.take(30)
            else {
                val norm = DigitUtils.normalizeForSearch(raw)
                val allowPhone = raw.none { it.isLetter() }
                val phoneNorm = if (allowPhone) PhoneNormalizer.normalize(raw) else ""
                activeCustomers.filter { item ->
                    item.allSubscriptions.any { DigitUtils.normalizeForSearch(it).contains(norm) } ||
                        item.customer.normalizedName.contains(norm) ||
                        (phoneNorm.isNotEmpty() && item.allPhones.any { PhoneNormalizer.normalize(it).contains(phoneNorm) })
                }.take(30)
            }
        }
        AlertDialog(
            onDismissRequest = { showCustomerPicker = false },
            title = { Text(if (s.isPersian) "انتخاب مشتری" else "Select Customer", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text(if (s.isPersian) "جستجو..." else "Search...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    filtered.forEach { item ->
                        val label = item.customer.fullName.ifBlank { item.allSubscriptions.joinToString(" • ") }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    customerName = label
                                    if (description.isBlank() && item.allSubscriptions.isNotEmpty()) {
                                        description = item.allSubscriptions.joinToString(" و ")
                                    }
                                    showCustomerPicker = false
                                }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        PhoneNormalizer.formatForDisplay(item.customer.phoneNumber),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCustomerPicker = false }) { Text(s.close) }
            }
        )
    }

    // ---- Add / Edit Bank Card Dialog ----
    if (showCardDialog) {
        var cardNum by remember(editingCard) { mutableStateOf(editingCard?.cardNumber.orEmpty()) }
        var holder by remember(editingCard) { mutableStateOf(editingCard?.holderName.orEmpty()) }
        var bank by remember(editingCard) { mutableStateOf(editingCard?.bankName.orEmpty()) }
        var makeDefault by remember(editingCard) { mutableStateOf(editingCard?.isDefault ?: bankCards.isEmpty()) }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showCardDialog = false },
            title = {
                Text(
                    if (editingCard != null) {
                        if (s.isPersian) "ویرایش شماره کارت" else "Edit Bank Card"
                    } else {
                        if (s.isPersian) "ثبت شماره کارت" else "Add Bank Card"
                    },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = cardNum,
                            onValueChange = { input ->
                                cardNum = DigitUtils.toAsciiDigits(input).filter { it.isDigit() }.take(16)
                                errorMsg = null
                            },
                            label = { Text(if (s.isPersian) "شماره کارت (16 رقم)" else "Card Number (16 digits)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = errorMsg != null,
                            supportingText = errorMsg?.let { { Text(it) } },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = holder,
                        onValueChange = { holder = it },
                        label = { Text(if (s.isPersian) "نام صاحب کارت (اختیاری)" else "Card Holder (Optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bank,
                        onValueChange = { bank = it },
                        label = { Text(if (s.isPersian) "نام بانک (اختیاری)" else "Bank Name (Optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(if (s.isPersian) "کارت پیش‌فرض" else "Default Card", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = makeDefault, onCheckedChange = { makeDefault = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (cardNum.length < 12) {
                            errorMsg = if (s.isPersian) "شماره کارت معتبر وارد کنید." else "Enter a valid card number."
                            return@Button
                        }
                        onSaveCard(editingCard?.id, cardNum, holder, bank, makeDefault) { result ->
                            result.onSuccess { newId ->
                                selectedCardId = newId
                                showCardDialog = false
                                editingCard = null
                                onNotify(if (s.isPersian) "شماره کارت ذخیره شد." else "Card saved.")
                            }.onFailure {
                                errorMsg = if (s.isPersian) "شماره کارت نامعتبر است." else "Invalid card number."
                            }
                        }
                    }
                ) { Text(s.save) }
            },
            dismissButton = {
                TextButton(onClick = { showCardDialog = false }) { Text(s.cancel) }
            }
        )
    }

    // ---- Live Invoice Image Preview Dialog ----
    previewInvoice?.let { inv ->
        val bitmap: Bitmap = remember(inv) { InvoiceImageGenerator.render(inv) }
        DisposableEffect(bitmap) {
            onDispose {
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        }
        var isSaving by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!isSaving) previewInvoice = null },
            title = {
                Text(
                    if (s.isPersian) "پیش‌نمایش فاکتور" else "Invoice Preview",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Invoice preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1080f / 1440f)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Text(
                        text = if (s.isPersian) "پس از تأیید، عکس با کیفیت در گالری (Pictures/Cliento) ذخیره می‌شود."
                        else "On confirm, the HD image saves to Gallery (Pictures/Cliento).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSaving,
                    onClick = {
                        isSaving = true
                        scope.launch {
                            val saveResult = withContext(Dispatchers.IO) {
                                val exportBitmap = InvoiceImageGenerator.render(inv)
                                val res = InvoiceImageGenerator.saveBitmapToGallery(
                                    context = context,
                                    bitmap = exportBitmap,
                                    fileName = "Cliento_${inv.invoiceNumber}"
                                )
                                if (!exportBitmap.isRecycled) exportBitmap.recycle()
                                res
                            }
                            isSaving = false
                            saveResult.onSuccess { path ->
                                if (!isPreviewExisting) {
                                    onSaveInvoice(inv) {}
                                }
                                previewInvoice = null
                                onNotify(
                                    if (s.isPersian) "فاکتور با موفقیت ذخیره شد ($path)"
                                    else "Invoice saved ($path)"
                                )
                            }.onFailure { err ->
                                onNotify(err.message ?: if (s.isPersian) "خطا در ذخیره عکس." else "Failed to save image.")
                            }
                        }
                    }
                ) {
                    Icon(Icons.Rounded.Download, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (s.isPersian) "تأیید و ذخیره" else "Confirm & Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { previewInvoice = null }) { Text(s.cancel) }
            }
        )
    }

    // ---- Delete Invoice Confirmation ----
    deleteConfirmInvoice?.let { inv ->
        AlertDialog(
            onDismissRequest = { deleteConfirmInvoice = null },
            title = { Text(s.confirmDeleteTitle) },
            text = {
                Text(
                    if (s.isPersian) "فاکتور #${inv.invoiceNumber} برای «${inv.customerName}» حذف شود؟"
                    else "Delete invoice #${inv.invoiceNumber} for ${inv.customerName}?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteInvoice(inv)
                        deleteConfirmInvoice = null
                    }
                ) { Text(s.delete) }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmInvoice = null }) { Text(s.cancel) }
            }
        )
    }
}
