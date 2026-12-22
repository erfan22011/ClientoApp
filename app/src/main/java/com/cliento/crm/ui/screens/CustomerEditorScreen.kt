package com.cliento.crm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cliento.crm.core.util.CurrencyFormatter
import com.cliento.crm.core.util.CustomerValidator
import com.cliento.crm.core.util.DateUtils
import com.cliento.crm.core.util.PhoneNormalizer
import com.cliento.crm.core.util.ValidationError
import com.cliento.crm.data.local.GroupWithCount
import com.cliento.crm.data.local.PurchaseStatus
import com.cliento.crm.data.local.TagWithCount
import com.cliento.crm.data.preferences.CurrencyUnit
import com.cliento.crm.data.repository.ClientoRepository
import com.cliento.crm.ui.i18n.LocalStrings
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerEditorScreen(
    customerId: Long?,
    initialPhone: String = "",
    initialSubscription: String = "",
    repository: ClientoRepository,
    groups: List<GroupWithCount>,
    tags: List<TagWithCount>,
    currency: CurrencyUnit,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit
) {
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()

    val stringListSaver = remember {
        listSaver<List<String>, String>(
            save = { ArrayList(it) },
            restore = { it }
        )
    }
    var fullName by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable(initialPhone) { mutableStateOf(initialPhone) }
    var extraPhones by rememberSaveable(stateSaver = stringListSaver) { mutableStateOf(emptyList()) }
    var subscription by rememberSaveable(initialSubscription) { mutableStateOf(initialSubscription) }
    var extraSubscriptions by rememberSaveable(stateSaver = stringListSaver) { mutableStateOf(emptyList()) }
    var status by rememberSaveable { mutableStateOf(PurchaseStatus.PURCHASED) }
    var hasDebt by rememberSaveable { mutableStateOf(false) }
    var debtAmountText by rememberSaveable { mutableStateOf("") }
    var debtNote by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("0") }
    var notes by rememberSaveable { mutableStateOf("") }
    var lastMessageText by rememberSaveable { mutableStateOf("") }
    var selectedGroupIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var selectedTagIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var errors by remember { mutableStateOf<List<ValidationError>>(emptyList()) }
    var extraPhoneError by remember { mutableStateOf<String?>(null) }
    var dateError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(customerId) {
        if (customerId != null && customerId > 0L) {
            val loaded = repository.getCustomer(customerId)
            if (loaded != null) {
                fullName = loaded.customer.fullName
                phone = loaded.customer.phoneNumber
                extraPhones = loaded.extraPhones.map { it.phoneNumber }
                subscription = loaded.customer.subscriptionName
                extraSubscriptions = loaded.extraSubscriptions.map { it.subscriptionName }
                status = loaded.customer.purchaseStatus
                hasDebt = loaded.customer.hasDebt
                debtAmountText = if (loaded.customer.debtAmount > 0L) loaded.customer.debtAmount.toString() else ""
                debtNote = loaded.customer.debtNote
                amountText = loaded.customer.purchaseAmount.toString()
                notes = loaded.customer.notes
                lastMessageText = DateUtils.formatExportDate(loaded.customer.lastMessageAt)
                selectedGroupIds = loaded.groups.map { it.id }.toSet()
                selectedTagIds = loaded.tags.map { it.id }.toSet()
            }
        }
    }

    val unitLabel = if (currency == CurrencyUnit.TOMAN) s.toman else s.rial
    val extraSubLabel = if (s.isPersian) "اشتراک دیگر" else "Extra subscription"
    val extraPhoneLabel = if (s.isPersian) "شماره دیگر" else "Extra phone"

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(if (customerId == null || customerId == 0L) s.newCustomer else s.editCustomer) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.back)
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Button(
                        onClick = {
                            if (isSaving) return@Button
                            scope.launch {
                                val nonBlankExtraPhones = extraPhones.map { it.trim() }.filter { it.isNotEmpty() }
                                val allNormalized = (listOf(phone) + nonBlankExtraPhones)
                                    .map { PhoneNormalizer.normalize(it) }
                                val hasInternalDup = allNormalized.filter { it.isNotEmpty() }.let { list ->
                                    list.toSet().size != list.size
                                }
                                val isPrimaryDup = repository.isPhoneTaken(phone, excludeCustomerId = customerId)
                                val validationErrors = CustomerValidator.validate(
                                    subscriptionName = subscription,
                                    phoneNumber = phone,
                                    purchaseAmountRaw = amountText,
                                    isDuplicatePhone = isPrimaryDup || hasInternalDup
                                )
                                if (validationErrors.isNotEmpty()) {
                                    errors = validationErrors
                                    return@launch
                                }

                                // Validate extra phones
                                var extraErr: String? = null
                                for (ep in nonBlankExtraPhones) {
                                    if (!PhoneNormalizer.isValid(ep)) {
                                        extraErr = s.errPhoneInvalid
                                        break
                                    }
                                    if (repository.isPhoneTaken(ep, excludeCustomerId = customerId)) {
                                        extraErr = s.errPhoneDuplicate
                                        break
                                    }
                                }
                                if (extraErr != null) {
                                    extraPhoneError = extraErr
                                    return@launch
                                }

                                val lastMsgAt = if (lastMessageText.isBlank()) {
                                    null
                                } else {
                                    val parsed = DateUtils.parseFlexibleDate(lastMessageText)
                                    if (parsed == null) {
                                        dateError = s.invalidDateError
                                        return@launch
                                    }
                                    parsed
                                }

                                isSaving = true
                                val amount = CurrencyFormatter.parseAmount(amountText) ?: 0L
                                val parsedDebtAmount = if (hasDebt) {
                                    CurrencyFormatter.parseAmount(debtAmountText) ?: 0L
                                } else 0L
                                val result = repository.saveCustomer(
                                    id = customerId,
                                    fullName = fullName,
                                    phoneNumber = phone,
                                    subscriptionName = subscription,
                                    purchaseStatus = status,
                                    purchaseAmount = amount,
                                    notes = notes,
                                    lastMessageAt = lastMsgAt,
                                    groupIds = selectedGroupIds,
                                    tagIds = selectedTagIds,
                                    extraPhones = nonBlankExtraPhones,
                                    extraSubscriptions = extraSubscriptions.map { it.trim() }.filter { it.isNotEmpty() },
                                    hasDebt = hasDebt,
                                    debtAmount = parsedDebtAmount,
                                    debtNote = if (hasDebt) debtNote else ""
                                )
                                isSaving = false
                                result.onSuccess { savedId ->
                                    onSaved(savedId)
                                }.onFailure { err ->
                                    when (err.message) {
                                        "DUPLICATE_PHONE" -> errors = listOf(ValidationError.PHONE_DUPLICATE)
                                        "INVALID_EXTRA_PHONE" -> extraPhoneError = s.errPhoneInvalid
                                    }
                                }
                            }
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(s.save, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Primary subscription + dynamic "+" button when non-blank
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = subscription,
                    onValueChange = { subscription = it; errors = emptyList() },
                    label = { Text(s.subscriptionName) },
                    isError = ValidationError.SUBSCRIPTION_REQUIRED in errors,
                    supportingText = if (ValidationError.SUBSCRIPTION_REQUIRED in errors) { { Text(s.errSubscriptionRequired) } } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                if (subscription.isNotBlank() && extraSubscriptions.isEmpty()) {
                    IconButton(
                        onClick = { extraSubscriptions = extraSubscriptions + "" }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddCircle,
                            contentDescription = extraSubLabel,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            // Extra subscriptions
            extraSubscriptions.forEachIndexed { index, subValue ->
                val isLast = index == extraSubscriptions.lastIndex
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OutlinedTextField(
                        value = subValue,
                        onValueChange = { updated ->
                            extraSubscriptions = extraSubscriptions.toMutableList().apply { set(index, updated) }
                        },
                        label = { Text("$extraSubLabel ${index + 2}") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    if (isLast && subValue.isNotBlank()) {
                        IconButton(
                            onClick = { extraSubscriptions = extraSubscriptions + "" },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddCircle,
                                contentDescription = extraSubLabel,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            extraSubscriptions = extraSubscriptions.toMutableList().apply { removeAt(index) }
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = s.delete,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Primary phone + dynamic "+" button when non-blank
            val phoneErr = when {
                ValidationError.PHONE_REQUIRED in errors -> s.errPhoneRequired
                ValidationError.PHONE_INVALID in errors -> s.errPhoneInvalid
                ValidationError.PHONE_DUPLICATE in errors -> s.errPhoneDuplicate
                else -> null
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it; errors = emptyList(); extraPhoneError = null },
                        label = { Text(s.phoneNumber) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        isError = phoneErr != null,
                        supportingText = phoneErr?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                if (phone.isNotBlank() && extraPhones.isEmpty()) {
                    IconButton(
                        onClick = { extraPhones = extraPhones + "" }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddCircle,
                            contentDescription = extraPhoneLabel,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            // Extra phones
            extraPhones.forEachIndexed { index, phoneValue ->
                val isLast = index == extraPhones.lastIndex
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = phoneValue,
                            onValueChange = { updated ->
                                extraPhones = extraPhones.toMutableList().apply { set(index, updated) }
                                extraPhoneError = null
                            },
                            label = { Text("$extraPhoneLabel ${index + 2}") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            isError = isLast && extraPhoneError != null,
                            supportingText = if (isLast && extraPhoneError != null) { { Text(extraPhoneError!!) } } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (isLast && phoneValue.isNotBlank()) {
                        IconButton(
                            onClick = { extraPhones = extraPhones + "" },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddCircle,
                                contentDescription = extraPhoneLabel,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            extraPhones = extraPhones.toMutableList().apply { removeAt(index) }
                            extraPhoneError = null
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = s.delete,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text(s.fullName) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.purchaseStatus,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(end = 4.dp)
                )
                FilterChip(
                    selected = status == PurchaseStatus.PURCHASED,
                    onClick = { status = PurchaseStatus.PURCHASED },
                    label = { Text(s.purchased, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
                FilterChip(
                    selected = status == PurchaseStatus.NOT_PURCHASED,
                    onClick = { status = PurchaseStatus.NOT_PURCHASED },
                    label = { Text(s.notPurchased, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
                FilterChip(
                    selected = hasDebt,
                    onClick = { hasDebt = !hasDebt },
                    label = {
                        Text(
                            if (s.isPersian) "بدهی" else "Debt",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            if (hasDebt) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = debtAmountText,
                            onValueChange = { debtAmountText = it },
                            label = {
                                Text(
                                    if (s.isPersian) "مبلغ بدهی ($unitLabel)" else "Debt ($unitLabel)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = debtNote,
                        onValueChange = { debtNote = it },
                        label = {
                            Text(
                                if (s.isPersian) "یادداشت بدهی" else "Debt note",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it; errors = emptyList() },
                        label = { Text("${s.purchaseAmount} ($unitLabel)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = ValidationError.INVALID_AMOUNT in errors,
                        supportingText = if (ValidationError.INVALID_AMOUNT in errors) { { Text(s.errInvalidAmount) } } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = lastMessageText,
                        onValueChange = { lastMessageText = it; dateError = null },
                        label = { Text(s.lastMessage, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        placeholder = { Text("YYYY-MM-DD", maxLines = 1) },
                        isError = dateError != null,
                        supportingText = dateError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(s.notes) },
                minLines = 1,
                maxLines = 3,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (groups.isNotEmpty()) {
                Text(s.groupLabel, style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    groups.forEach { g ->
                        val active = g.group.id in selectedGroupIds
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedGroupIds = if (active) selectedGroupIds - g.group.id else selectedGroupIds + g.group.id
                            },
                            label = { Text(g.group.name) }
                        )
                    }
                }
            }

            if (tags.isNotEmpty()) {
                Text(s.tagsLabel, style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    tags.forEach { t ->
                        val active = t.tag.id in selectedTagIds
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedTagIds = if (active) selectedTagIds - t.tag.id else selectedTagIds + t.tag.id
                            },
                            label = { Text(t.tag.name) }
                        )
                    }
                }
            }
        }
    }
}
