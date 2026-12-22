package com.cliento.crm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cliento.crm.core.util.DigitUtils
import com.cliento.crm.core.util.PhoneNormalizer
import com.cliento.crm.data.local.CustomerEntity
import com.cliento.crm.data.local.CustomerWithRelations
import com.cliento.crm.data.local.GroupWithCount
import com.cliento.crm.data.local.PurchaseStatus
import com.cliento.crm.data.local.SmsTemplateEntity
import com.cliento.crm.ui.MainViewModel
import com.cliento.crm.ui.i18n.LocalStrings
import kotlinx.coroutines.delay

@Composable
fun SmsScreen(
    groups: List<GroupWithCount>,
    templates: List<SmsTemplateEntity>,
    bulkRecipients: List<CustomerWithRelations>,
    initialTab: Int = 0,
    onLoadBulkByGroup: (Long) -> Unit,
    onLoadBulkByStatus: (PurchaseStatus) -> Unit,
    onClearBulk: () -> Unit,
    onRecordPrepared: (Int, String) -> Unit,
    onConfirmSent: (Collection<Long>, String) -> Unit,
    onSaveTemplate: (id: Long?, title: String, body: String) -> Unit,
    onDeleteTemplate: (SmsTemplateEntity) -> Unit,
    onSearchCustomers: suspend (String) -> List<CustomerEntity>,
    onNotify: (String) -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var tab by remember(initialTab) { mutableIntStateOf(initialTab) }

    var recipientInput by remember { mutableStateOf("") }
    var resolvedCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var searchMatches by remember { mutableStateOf<List<CustomerEntity>>(emptyList()) }
    var messageBody by remember { mutableStateOf("") }
    var confirmedIds by remember(bulkRecipients) { mutableStateOf<Set<Long>>(emptySet()) }
    var showTemplateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(recipientInput) {
        val raw = recipientInput.trim()
        if (raw.isEmpty()) {
            searchMatches = emptyList()
            resolvedCustomer = null
            return@LaunchedEffect
        }
        // If user already selected this exact customer's phone, keep it.
        if (resolvedCustomer?.phoneNumber == raw || resolvedCustomer?.subscriptionName == raw) {
            return@LaunchedEffect
        }
        resolvedCustomer = null
        delay(180)
        val matches = onSearchCustomers(raw)
        searchMatches = matches
        val normQuery = DigitUtils.normalizeForSearch(raw)
        val exactMatch = matches.firstOrNull {
            it.normalizedSubscription == normQuery || it.normalizedPhone == PhoneNormalizer.normalize(raw)
        }
        if (exactMatch != null) {
            resolvedCustomer = exactMatch
        } else if (matches.size == 1 && !PhoneNormalizer.isValid(raw)) {
            resolvedCustomer = matches.first()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(s.singleSms) })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(s.bulkSmsQueue) })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text(s.templates) })
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Honest safety notice banner
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(s.smsNoticeTitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Spacer(Modifier.height(2.dp))
                            Text(s.smsNoticeBody, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }

            when (tab) {
                0 -> {
                    item {
                        OutlinedTextField(
                            value = recipientInput,
                            onValueChange = { recipientInput = it },
                            label = { Text(s.recipientPhone) },
                            placeholder = { Text(s.recipientLookupHint) },
                            leadingIcon = { Icon(Icons.Rounded.PersonSearch, null) },
                            trailingIcon = {
                                if (recipientInput.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            recipientInput = ""
                                            resolvedCustomer = null
                                            searchMatches = emptyList()
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = s.clear)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    resolvedCustomer?.let { match ->
                        item {
                            val label = listOf(match.subscriptionName, match.fullName)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = s.matchedCustomerLabel(label),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Text(
                                                text = PhoneNormalizer.formatForDisplay(match.phoneNumber),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (searchMatches.isNotEmpty() && resolvedCustomer == null) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                searchMatches.take(5).forEach { candidate ->
                                    val title = candidate.subscriptionName.ifBlank { candidate.fullName }
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        onClick = {
                                            resolvedCustomer = candidate
                                            recipientInput = candidate.phoneNumber
                                            searchMatches = emptyList()
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                if (candidate.fullName.isNotBlank() && candidate.subscriptionName.isNotBlank()) {
                                                    Text(candidate.fullName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                Text(
                                                    text = PhoneNormalizer.formatForDisplay(candidate.phoneNumber),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (templates.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                templates.forEach { t ->
                                    FilterChip(
                                        selected = messageBody == t.body,
                                        onClick = { messageBody = t.body },
                                        label = { Text(t.title) }
                                    )
                                }
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = messageBody,
                            onValueChange = { messageBody = it },
                            label = { Text(s.messageText) },
                            supportingText = { Text(s.placeholdersHint) },
                            minLines = 4,
                            maxLines = 8,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Button(
                            onClick = {
                                val targetPhone = resolvedCustomer?.phoneNumber ?: recipientInput
                                if (!PhoneNormalizer.isValid(targetPhone)) {
                                    val err = if (recipientInput.isNotBlank() && searchMatches.isEmpty()) {
                                        s.noMatchingCustomer
                                    } else {
                                        s.errPhoneInvalid
                                    }
                                    onNotify(err)
                                    return@Button
                                }
                                val displayName = resolvedCustomer?.fullName?.ifBlank { resolvedCustomer?.subscriptionName.orEmpty() }.orEmpty()
                                val subName = resolvedCustomer?.subscriptionName.orEmpty()
                                val personalized = messageBody
                                    .replace("{name}", displayName)
                                    .replace("{subscription}", subName)
                                val ok = MainViewModel.openSmsComposer(context, targetPhone, personalized)
                                if (ok) {
                                    onRecordPrepared(1, "Single SMS opened for ${PhoneNormalizer.normalize(targetPhone)}")
                                } else {
                                    onNotify(s.noSmsAppError)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Sms, null)
                            Spacer(Modifier.width(8.dp))
                            Text(s.openSmsApp)
                        }
                    }
                }

                1 -> {
                    item {
                        Text(s.prepareFromStatus, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = false,
                                onClick = { onLoadBulkByStatus(PurchaseStatus.PURCHASED) },
                                label = { Text(s.purchased) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { onLoadBulkByStatus(PurchaseStatus.NOT_PURCHASED) },
                                label = { Text(s.notPurchased) }
                            )
                        }
                    }
                    if (groups.isNotEmpty()) {
                        item {
                            Text(s.prepareFromGroup, style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                groups.forEach { g ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { onLoadBulkByGroup(g.group.id) },
                                        label = { Text("${g.group.name} (${g.customerCount})") }
                                    )
                                }
                            }
                        }
                    }
                    if (templates.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                templates.forEach { t ->
                                    FilterChip(
                                        selected = messageBody == t.body,
                                        onClick = { messageBody = t.body },
                                        label = { Text(t.title) }
                                    )
                                }
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = messageBody,
                            onValueChange = { messageBody = it },
                            label = { Text(s.messageText) },
                            supportingText = { Text(s.placeholdersHint) },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (bulkRecipients.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    DigitUtils.localizeDigits(s.recipientsReady(bulkRecipients.size), s.isPersian),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                TextButton(onClick = onClearBulk) { Text(s.clear) }
                            }
                        }
                        item {
                            FilledTonalButton(
                                onClick = {
                                    val ids = bulkRecipients.map { it.customer.id }
                                    confirmedIds = confirmedIds + ids
                                    onConfirmSent(ids, messageBody)
                                    onNotify(s.messageSentRecorded)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.markAllConfirmed)
                            }
                        }
                        items(bulkRecipients, key = { "sms_${it.customer.id}" }) { item ->
                            val c = item.customer
                            val displayName = c.fullName.ifBlank { c.subscriptionName }
                            val isConfirmed = c.id in confirmedIds
                            val personalized = messageBody
                                .replace("{name}", displayName)
                                .replace("{subscription}", c.subscriptionName)

                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(displayName, style = MaterialTheme.typography.titleSmall)
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Text(
                                                PhoneNormalizer.formatForDisplay(c.phoneNumber),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val ok = MainViewModel.openSmsComposer(context, c.phoneNumber, personalized)
                                            if (!ok) onNotify(s.noSmsAppError)
                                        }
                                    ) {
                                        Text(s.openNextSms)
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    IconButton(
                                        onClick = {
                                            if (!isConfirmed) {
                                                confirmedIds = confirmedIds + c.id
                                                onConfirmSent(listOf(c.id), personalized)
                                            }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = s.confirmSentManually,
                                            tint = if (isConfirmed) MaterialTheme.colorScheme.secondary
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        Button(
                            onClick = { showTemplateDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Add, null)
                            Spacer(Modifier.width(6.dp))
                            Text(s.newTemplate)
                        }
                    }
                    if (templates.isEmpty()) {
                        item {
                            Text(s.empty, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(templates, key = { "tpl_${it.id}" }) { tpl ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tpl.title, style = MaterialTheme.typography.titleSmall)
                                        Spacer(Modifier.height(2.dp))
                                        Text(tpl.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { onDeleteTemplate(tpl) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showTemplateDialog) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTemplateDialog = false },
            title = { Text(s.newTemplate) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(s.templateTitle) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text(s.templateBody) },
                        supportingText = { Text(s.placeholdersHint) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank() && body.isNotBlank()) {
                            onSaveTemplate(null, title, body)
                            showTemplateDialog = false
                        }
                    }
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showTemplateDialog = false }) { Text(s.cancel) } }
        )
    }
}
