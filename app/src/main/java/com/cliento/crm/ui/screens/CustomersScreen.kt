package com.cliento.crm.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import com.cliento.crm.core.util.CurrencyFormatter
import com.cliento.crm.core.util.DateUtils
import com.cliento.crm.core.util.DigitUtils
import com.cliento.crm.core.util.PhoneNormalizer
import com.cliento.crm.data.local.CustomerFilter
import com.cliento.crm.data.local.CustomerSortOption
import com.cliento.crm.data.local.CustomerWithRelations
import com.cliento.crm.data.local.GroupWithCount
import com.cliento.crm.data.local.PurchaseStatus
import com.cliento.crm.data.local.TagWithCount
import com.cliento.crm.data.preferences.CurrencyUnit
import com.cliento.crm.data.preferences.CustomerViewMode
import com.cliento.crm.ui.i18n.LocalStrings
import com.cliento.crm.ui.theme.parseColorHex

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomersScreen(
    pagedItems: LazyPagingItems<CustomerWithRelations>,
    filter: CustomerFilter,
    selectedIds: Set<Long>,
    viewMode: CustomerViewMode,
    currency: CurrencyUnit,
    groups: List<GroupWithCount>,
    tags: List<TagWithCount>,
    subscriptions: List<String>,
    onSearchChange: (String) -> Unit,
    onUpdateFilter: ((CustomerFilter) -> CustomerFilter) -> Unit,
    onClearFilters: () -> Unit,
    onToggleViewMode: () -> Unit,
    onToggleSelect: (Long) -> Unit,
    onClearSelection: () -> Unit,
    onAddCustomer: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onEditCustomer: (Long) -> Unit,
    onQuickSms: (CustomerWithRelations) -> Unit,
    onDebtReminderSms: (CustomerWithRelations) -> Unit,
    onBulkSms: () -> Unit,
    onBulkExport: () -> Unit,
    onBulkDelete: () -> Unit,
    onBulkRestore: () -> Unit,
    onBulkPermanentDelete: () -> Unit,
    onBulkAddGroup: (Long) -> Unit,
    onBulkRemoveGroup: (Long) -> Unit,
    onBulkAddTag: (Long) -> Unit,
    onBulkRemoveTag: (Long) -> Unit
) {
    val s = LocalStrings.current
    var showFilterSheet by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showPermanentDeleteConfirm by remember { mutableStateOf(false) }
    var showGroupPickerMode by remember { mutableStateOf<Boolean?>(null) } // true=add, false=remove
    var showTagPickerMode by remember { mutableStateOf<Boolean?>(null) } // true=add, false=remove

    Scaffold(
        floatingActionButton = {
            if (selectedIds.isEmpty() && !filter.onlyDeleted) {
                FloatingActionButton(
                    onClick = onAddCustomer,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = s.addCustomer)
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            // Selection Action Bar OR Search Bar
            if (selectedIds.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onClearSelection) {
                                Icon(Icons.Rounded.Close, contentDescription = s.close)
                            }
                            Text(
                                text = DigitUtils.localizeDigits(s.selectedCount(selectedIds.size), s.isPersian),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            if (filter.onlyDeleted) {
                                IconButton(onClick = onBulkRestore) {
                                    Icon(Icons.Rounded.RestoreFromTrash, contentDescription = s.restore)
                                }
                                IconButton(onClick = { showPermanentDeleteConfirm = true }) {
                                    Icon(Icons.Rounded.DeleteForever, contentDescription = s.deleteForever, tint = MaterialTheme.colorScheme.error)
                                }
                            } else {
                                IconButton(onClick = onBulkSms) {
                                    Icon(Icons.Rounded.Sms, contentDescription = s.bulkSms)
                                }
                                IconButton(onClick = onBulkExport) {
                                    Icon(Icons.Rounded.Download, contentDescription = s.exportSelected)
                                }
                                IconButton(onClick = { showDeleteConfirm = true }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        if (!filter.onlyDeleted) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(onClick = { showGroupPickerMode = true }) {
                                    Icon(Icons.Rounded.GroupAdd, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.bulkAddGroup, style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(onClick = { showGroupPickerMode = false }) {
                                    Text(s.bulkRemoveGroup, style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(onClick = { showTagPickerMode = true }) {
                                    Icon(Icons.Rounded.Label, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.bulkAddTag, style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(onClick = { showTagPickerMode = false }) {
                                    Text(s.bulkRemoveTag, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            } else {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        OutlinedTextField(
                            value = filter.query,
                            onValueChange = onSearchChange,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(s.searchCustomersHint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (filter.query.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = s.clear)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = filter.activeFilterCount > 0,
                                onClick = { showFilterSheet = true },
                                label = {
                                    val countTxt = if (filter.activeFilterCount > 0) {
                                        " (${DigitUtils.localizeDigits(filter.activeFilterCount.toString(), s.isPersian)})"
                                    } else ""
                                    Text("${s.filters}$countTxt")
                                },
                                leadingIcon = { Icon(Icons.Rounded.FilterList, null, modifier = Modifier.size(18.dp)) }
                            )
                            Box {
                                FilterChip(
                                    selected = filter.sort != CustomerSortOption.CREATED_DESC,
                                    onClick = { showSortMenu = true },
                                    label = { Text(s.sort) },
                                    leadingIcon = { Icon(Icons.Rounded.Sort, null, modifier = Modifier.size(18.dp)) }
                                )
                                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                    val options = listOf(
                                        CustomerSortOption.CREATED_DESC to s.sortCreatedDesc,
                                        CustomerSortOption.UPDATED_DESC to s.sortUpdatedDesc,
                                        CustomerSortOption.NAME_ASC to s.sortNameAsc,
                                        CustomerSortOption.AMOUNT_DESC to s.sortAmountDesc,
                                        CustomerSortOption.AMOUNT_ASC to s.sortAmountAsc,
                                        CustomerSortOption.LAST_MESSAGE_ASC to s.sortLastMsgAsc,
                                        CustomerSortOption.LAST_MESSAGE_DESC to s.sortLastMsgDesc
                                    )
                                    options.forEach { (opt, label) ->
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            onClick = {
                                                onUpdateFilter { it.copy(sort = opt) }
                                                showSortMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                            FilterChip(
                                selected = filter.onlyWithDebt,
                                onClick = { onUpdateFilter { it.copy(onlyWithDebt = !it.onlyWithDebt) } },
                                label = {
                                    Text(
                                        if (s.isPersian) "بدهی‌ها" else "Debts",
                                        color = if (filter.onlyWithDebt) Color(0xFFDC2626) else Color.Unspecified
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.WarningAmber,
                                        null,
                                        tint = Color(0xFFDC2626),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                            FilterChip(
                                selected = filter.onlyDeleted,
                                onClick = { onUpdateFilter { it.copy(onlyDeleted = !it.onlyDeleted) } },
                                label = { Text(if (filter.onlyDeleted) s.trash else s.activeCustomers) }
                            )
                            FilterChip(
                                selected = false,
                                onClick = onToggleViewMode,
                                label = { Text(if (viewMode == CustomerViewMode.MODERN_CARDS) s.viewCompact else s.viewCards) },
                                leadingIcon = {
                                    Icon(
                                        if (viewMode == CustomerViewMode.MODERN_CARDS) Icons.Rounded.ViewList else Icons.Rounded.ViewAgenda,
                                        null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                            if (filter.activeFilterCount > 0) {
                                TextButton(onClick = onClearFilters) {
                                    Text(s.clearFilters)
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Paged list
            val isRefreshing = pagedItems.loadState.refresh is LoadState.Loading
            if (isRefreshing && filter.query.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (pagedItems.itemCount == 0 && !isRefreshing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (filter.query.isNotBlank()) {
                            Icon(
                                imageVector = Icons.Rounded.SearchOff,
                                contentDescription = null,
                                modifier = Modifier.size(56.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = if (s.isPersian) "مشتری یا اشتراکی یافت نشد" else "No matching customer or subscription",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (s.isPersian) {
                                    "هیچ نتیجه‌ای برای «${filter.query.trim()}» در لیست وجود ندارد."
                                } else {
                                    "No customer or subscription matches \"${filter.query.trim()}\"."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(14.dp))
                            OutlinedButton(onClick = { onSearchChange("") }) {
                                Text(s.clear)
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                modifier = Modifier.size(56.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(s.noCustomersFound, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                s.noCustomersHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = if (viewMode == CustomerViewMode.MODERN_CARDS) 14.dp else 0.dp,
                        vertical = if (viewMode == CustomerViewMode.MODERN_CARDS) 12.dp else 4.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (viewMode == CustomerViewMode.MODERN_CARDS) 10.dp else 0.dp)
                ) {
                    items(
                        count = pagedItems.itemCount,
                        key = pagedItems.itemKey { it.customer.id }
                    ) { index ->
                        val item = pagedItems[index] ?: return@items
                        val isSelected = item.customer.id in selectedIds
                        if (viewMode == CustomerViewMode.MODERN_CARDS) {
                            ModernCustomerCard(
                                item = item,
                                isSelected = isSelected,
                                selectionActive = selectedIds.isNotEmpty(),
                                currency = currency,
                                onClick = {
                                    if (selectedIds.isNotEmpty()) onToggleSelect(item.customer.id)
                                    else onOpenDetail(item.customer.id)
                                },
                                onLongClick = { onToggleSelect(item.customer.id) },
                                onSms = { onQuickSms(item) },
                                onDebtReminderSms = { onDebtReminderSms(item) },
                                onEdit = { onEditCustomer(item.customer.id) }
                            )
                        } else {
                            CompactCustomerRow(
                                item = item,
                                isSelected = isSelected,
                                selectionActive = selectedIds.isNotEmpty(),
                                currency = currency,
                                onClick = {
                                    if (selectedIds.isNotEmpty()) onToggleSelect(item.customer.id)
                                    else onOpenDetail(item.customer.id)
                                },
                                onLongClick = { onToggleSelect(item.customer.id) },
                                onSms = { onQuickSms(item) }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }

    if (showFilterSheet) {
        CustomerFilterBottomSheet(
            current = filter,
            groups = groups,
            tags = tags,
            subscriptions = subscriptions,
            onDismiss = { showFilterSheet = false },
            onApply = { updated ->
                onUpdateFilter { updated }
                showFilterSheet = false
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(s.confirmDeleteTitle) },
            text = { Text(s.confirmDeleteMessage) },
            confirmButton = {
                Button(
                    onClick = {
                        onBulkDelete()
                        showDeleteConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(s.delete) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(s.cancel) }
            }
        )
    }

    if (showPermanentDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showPermanentDeleteConfirm = false },
            title = { Text(s.deleteForever) },
            text = { Text(s.confirmPermanentDeleteMessage) },
            confirmButton = {
                Button(
                    onClick = {
                        onBulkPermanentDelete()
                        showPermanentDeleteConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(s.deleteForever) }
            },
            dismissButton = {
                TextButton(onClick = { showPermanentDeleteConfirm = false }) { Text(s.cancel) }
            }
        )
    }

    showGroupPickerMode?.let { isAdd ->
        AlertDialog(
            onDismissRequest = { showGroupPickerMode = null },
            title = { Text(if (isAdd) s.bulkAddGroup else s.bulkRemoveGroup) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (groups.isEmpty()) {
                        Text(s.noGroupsYet)
                    } else {
                        groups.forEach { g ->
                            TextButton(
                                onClick = {
                                    if (isAdd) onBulkAddGroup(g.group.id) else onBulkRemoveGroup(g.group.id)
                                    showGroupPickerMode = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(g.group.name, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showGroupPickerMode = null }) { Text(s.close) } }
        )
    }

    showTagPickerMode?.let { isAdd ->
        AlertDialog(
            onDismissRequest = { showTagPickerMode = null },
            title = { Text(if (isAdd) s.bulkAddTag else s.bulkRemoveTag) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (tags.isEmpty()) {
                        Text(s.empty)
                    } else {
                        tags.forEach { t ->
                            TextButton(
                                onClick = {
                                    if (isAdd) onBulkAddTag(t.tag.id) else onBulkRemoveTag(t.tag.id)
                                    showTagPickerMode = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(t.tag.name, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showTagPickerMode = null }) { Text(s.close) } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModernCustomerCard(
    item: CustomerWithRelations,
    isSelected: Boolean,
    selectionActive: Boolean,
    currency: CurrencyUnit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSms: () -> Unit,
    onDebtReminderSms: () -> Unit,
    onEdit: () -> Unit
) {
    val s = LocalStrings.current
    val c = item.customer
    val allSubs = item.allSubscriptions
    val isMultiSub = allSubs.size > 1
    val hasDebt = c.hasDebt
    val displayTitle = c.fullName.ifBlank { c.subscriptionName }
    val isPurchased = c.purchaseStatus == PurchaseStatus.PURCHASED
    val statusColor = if (isPurchased) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
    val debtRed = Color(0xFFDC2626)
    val multiAccent = Color(0xFF4F46E5)

    val cardBorderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        hasDebt -> debtRed.copy(alpha = 0.65f)
        isMultiSub -> multiAccent.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    }
    val cardBorderWidth = if (isSelected || hasDebt || isMultiSub) 1.4.dp else 1.dp
    val cardBgColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        hasDebt -> debtRed.copy(alpha = 0.045f)
        isMultiSub -> multiAccent.copy(alpha = 0.04f)
        else -> MaterialTheme.colorScheme.surface
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(width = cardBorderWidth, color = cardBorderColor),
        colors = CardDefaults.cardColors(containerColor = cardBgColor),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selectionActive) {
                    Checkbox(checked = isSelected, onCheckedChange = { onLongClick() })
                } else {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    hasDebt -> debtRed.copy(alpha = 0.14f)
                                    isMultiSub -> multiAccent.copy(alpha = 0.14f)
                                    else -> MaterialTheme.colorScheme.primaryContainer
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayTitle.trim().take(1).ifEmpty { "?" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                hasDebt -> debtRed
                                isMultiSub -> multiAccent
                                else -> MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (hasDebt) debtRed else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isMultiSub) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = multiAccent.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.Subscriptions,
                                        contentDescription = null,
                                        tint = multiAccent,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = if (s.isPersian) "چندتایی • ${allSubs.size}" else "Multi • ${allSubs.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = multiAccent,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        val phoneText = if (item.extraPhones.isNotEmpty()) {
                            "${PhoneNormalizer.formatForDisplay(c.phoneNumber)} (+${item.extraPhones.size})"
                        } else {
                            PhoneNormalizer.formatForDisplay(c.phoneNumber)
                        }
                        Text(
                            text = phoneText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (hasDebt) debtRed.copy(alpha = 0.14f) else statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = when {
                            hasDebt -> if (s.isPersian) "پرداخت نشده" else "Unpaid"
                            isPurchased -> s.purchased
                            else -> s.notPurchased
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasDebt) debtRed else statusColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Debt alert row with reminder SMS button
            if (hasDebt) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = debtRed.copy(alpha = 0.09f),
                    border = BorderStroke(1.dp, debtRed.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val debtTitle = if (s.isPersian) {
                                "کاربر ${c.subscriptionName} پرداخت انجام نشده"
                            } else {
                                "${c.subscriptionName} — payment unpaid"
                            }
                            Text(
                                text = debtTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = debtRed,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val debtMeta = buildList {
                                if (c.debtAmount > 0L) add(CurrencyFormatter.format(c.debtAmount, currency, s.isPersian))
                                if (c.debtNote.isNotBlank()) add(c.debtNote)
                            }.joinToString(" • ")
                            if (debtMeta.isNotBlank()) {
                                Text(
                                    text = debtMeta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = debtRed.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (!c.isDeleted && !selectionActive) {
                            Spacer(Modifier.width(6.dp))
                            TextButton(
                                onClick = onDebtReminderSms,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = debtRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (s.isPersian) "یادآوری" else "Remind",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = debtRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    allSubs.forEachIndexed { idx, subName ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isMultiSub) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (hasDebt) debtRed.copy(alpha = 0.7f) else multiAccent.copy(alpha = 0.75f))
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                text = subName,
                                style = if (idx == 0) MaterialTheme.typography.bodySmall else MaterialTheme.typography.labelSmall,
                                fontWeight = if (isMultiSub) FontWeight.Medium else FontWeight.Normal,
                                color = if (isMultiSub) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = CurrencyFormatter.format(c.purchaseAmount, currency, s.isPersian),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (!c.isDeleted && !selectionActive) {
                    Row {
                        IconButton(onClick = onSms) {
                            Icon(Icons.Rounded.Sms, contentDescription = s.sendSms, tint = MaterialTheme.colorScheme.secondary)
                        }
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Rounded.Edit, contentDescription = s.edit, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            if (item.tags.isNotEmpty() || item.groups.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item.tags.take(4).forEach { tag ->
                        val color = parseColorHex(tag.colorHex)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = color.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = tag.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = color,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactCustomerRow(
    item: CustomerWithRelations,
    isSelected: Boolean,
    selectionActive: Boolean,
    currency: CurrencyUnit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSms: () -> Unit
) {
    val s = LocalStrings.current
    val c = item.customer
    val displayTitle = c.fullName.ifBlank { c.subscriptionName }
    val isPurchased = c.purchaseStatus == PurchaseStatus.PURCHASED
    val dotColor = if (isPurchased) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surface
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionActive) {
            Checkbox(checked = isSelected, onCheckedChange = { onLongClick() })
        } else {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = PhoneNormalizer.formatForDisplay(c.phoneNumber),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = CurrencyFormatter.formatAmount(c.purchaseAmount, s.isPersian),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            if (c.subscriptionName.isNotBlank()) {
                Text(
                    text = c.subscriptionName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!c.isDeleted && !selectionActive) {
            IconButton(onClick = onSms, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Sms, contentDescription = s.sendSms, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomerFilterBottomSheet(
    current: CustomerFilter,
    groups: List<GroupWithCount>,
    tags: List<TagWithCount>,
    subscriptions: List<String>,
    onDismiss: () -> Unit,
    onApply: (CustomerFilter) -> Unit
) {
    val s = LocalStrings.current
    var status by remember { mutableStateOf(current.purchaseStatus) }
    var minText by remember { mutableStateOf(current.minAmount?.toString().orEmpty()) }
    var maxText by remember { mutableStateOf(current.maxAmount?.toString().orEmpty()) }
    var subText by remember { mutableStateOf(current.subscriptionName) }
    var groupId by remember { mutableStateOf(current.groupId) }
    var tagIds by remember { mutableStateOf(current.tagIds) }
    var fromText by remember { mutableStateOf(DateUtils.formatExportDate(current.lastMessageFrom)) }
    var toText by remember { mutableStateOf(DateUtils.formatExportDate(current.lastMessageTo)) }
    var noMsg by remember { mutableStateOf(current.onlyNoMessages) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(s.filters, style = MaterialTheme.typography.titleLarge)

            Text(s.purchaseStatus, style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = status == null, onClick = { status = null }, label = { Text(s.all) })
                FilterChip(
                    selected = status == PurchaseStatus.PURCHASED,
                    onClick = { status = PurchaseStatus.PURCHASED },
                    label = { Text(s.purchased) }
                )
                FilterChip(
                    selected = status == PurchaseStatus.NOT_PURCHASED,
                    onClick = { status = PurchaseStatus.NOT_PURCHASED },
                    label = { Text(s.notPurchased) }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = minText,
                    onValueChange = { minText = it },
                    label = { Text(s.minAmount) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = maxText,
                    onValueChange = { maxText = it },
                    label = { Text(s.maxAmount) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = subText,
                onValueChange = { subText = it },
                label = { Text(s.subscriptionName) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (subscriptions.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    subscriptions.take(6).forEach { sub ->
                        FilterChip(
                            selected = subText == sub,
                            onClick = { subText = if (subText == sub) "" else sub },
                            label = { Text(sub) }
                        )
                    }
                }
            }

            if (groups.isNotEmpty()) {
                Text(s.groupLabel, style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = groupId == null, onClick = { groupId = null }, label = { Text(s.all) })
                    groups.forEach { g ->
                        FilterChip(
                            selected = groupId == g.group.id,
                            onClick = { groupId = if (groupId == g.group.id) null else g.group.id },
                            label = { Text(g.group.name) }
                        )
                    }
                }
            }

            if (tags.isNotEmpty()) {
                Text(s.tagsLabel, style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tags.forEach { t ->
                        val active = t.tag.id in tagIds
                        FilterChip(
                            selected = active,
                            onClick = { tagIds = if (active) tagIds - t.tag.id else tagIds + t.tag.id },
                            label = { Text(t.tag.name) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(s.onlyNoMessages, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(checked = noMsg, onCheckedChange = { noMsg = it })
            }

            if (!noMsg) {
                OutlinedTextField(
                    value = fromText,
                    onValueChange = { fromText = it },
                    label = { Text(s.lastMessageFrom) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = toText,
                    onValueChange = { toText = it },
                    label = { Text(s.lastMessageTo) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onApply(current.clearFilters())
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(s.clearFilters)
                }
                Button(
                    onClick = {
                        onApply(
                            current.copy(
                                purchaseStatus = status,
                                minAmount = CurrencyFormatter.parseAmount(minText)?.takeIf { minText.isNotBlank() },
                                maxAmount = CurrencyFormatter.parseAmount(maxText)?.takeIf { maxText.isNotBlank() },
                                subscriptionName = subText.trim(),
                                groupId = groupId,
                                tagIds = tagIds,
                                onlyNoMessages = noMsg,
                                lastMessageFrom = if (noMsg) null else DateUtils.parseFlexibleDate(fromText),
                                lastMessageTo = if (noMsg) null else DateUtils.parseFlexibleDate(toText)
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(s.apply)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
