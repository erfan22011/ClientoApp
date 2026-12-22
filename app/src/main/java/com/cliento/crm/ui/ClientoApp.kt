package com.cliento.crm.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.paging.compose.collectAsLazyPagingItems
import com.cliento.crm.core.util.DigitUtils
import com.cliento.crm.data.io.DuplicateImportStrategy
import com.cliento.crm.data.local.PurchaseStatus
import com.cliento.crm.data.preferences.CustomerViewMode
import com.cliento.crm.ui.i18n.LocalStrings
import com.cliento.crm.ui.i18n.stringsFor
import com.cliento.crm.ui.screens.CustomerDetailScreen
import com.cliento.crm.ui.screens.CustomerEditorScreen
import com.cliento.crm.ui.screens.CustomersScreen
import com.cliento.crm.ui.screens.DashboardScreen
import com.cliento.crm.ui.screens.DebtsScreen
import com.cliento.crm.ui.screens.GroupsScreen
import com.cliento.crm.ui.screens.InvoicesScreen
import com.cliento.crm.ui.screens.LockScreen
import com.cliento.crm.ui.screens.OperationHistoryScreen
import com.cliento.crm.ui.screens.SettingsScreen
import com.cliento.crm.ui.screens.SmsScreen
import com.cliento.crm.ui.theme.ClientoTheme
import android.net.Uri

private object Routes {
    const val DASHBOARD = "dashboard"
    const val CUSTOMERS = "customers"
    const val GROUPS = "groups"
    const val SMS = "sms"
    const val SETTINGS = "settings"
    const val HISTORY = "history"
    const val DEBTS = "debts"
    const val INVOICES = "invoices"
    const val CUSTOMER_NEW = "customer/new?phone={phone}&sub={sub}"
    const val CUSTOMER_EDIT = "customer/edit/{id}"
    const val CUSTOMER_DETAIL = "customer/detail/{id}"

    fun customerNewRoute(phone: String = "", sub: String = ""): String {
        val encPhone = Uri.encode(phone)
        val encSub = Uri.encode(sub)
        return "customer/new?phone=$encPhone&sub=$encSub"
    }
}

private data class NavTab(val route: String, val icon: ImageVector, val label: String)

private data class PendingSmsRequest(
    val phone: String,
    val body: String,
    val onSuccess: () -> Unit
)

@Composable
fun ClientoAppRoot(
    viewModel: MainViewModel,
    isLocked: Boolean = false,
    lockError: String? = null,
    onUnlockClick: () -> Unit = {},
    onToggleAppLock: (Boolean) -> Unit = {}
) {
    val prefs by viewModel.preferences.collectAsState()
    val strings = remember(prefs.language) { stringsFor(prefs.language) }
    val layoutDirection = if (strings.isPersian) LayoutDirection.Rtl else LayoutDirection.Ltr

    ClientoTheme(themeMode = prefs.themeMode) {
        CompositionLocalProvider(
            LocalStrings provides strings,
            LocalLayoutDirection provides layoutDirection
        ) {
            if (isLocked) {
                LockScreen(
                    errorMessage = lockError,
                    onUnlockClick = onUnlockClick
                )
            } else {
                ClientoMainScaffold(
                    viewModel = viewModel,
                    onToggleAppLock = onToggleAppLock
                )
            }
        }
    }
}

@Composable
private fun ClientoMainScaffold(
    viewModel: MainViewModel,
    onToggleAppLock: (Boolean) -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val prefs by viewModel.preferences.collectAsState()
    val stats by viewModel.dashboardStats.collectAsState()
    val groups by viewModel.groups.collectAsState()
    val tags by viewModel.tags.collectAsState()
    val subscriptions by viewModel.subscriptionNames.collectAsState()
    val templates by viewModel.smsTemplates.collectAsState()
    val recentLogs by viewModel.recentLogs.collectAsState()
    val filter by viewModel.customerFilter.collectAsState()
    val selectedIds by viewModel.selectedCustomerIds.collectAsState()
    val bulkRecipients by viewModel.bulkSmsRecipients.collectAsState()
    val pagedCustomers = viewModel.pagedCustomers.collectAsLazyPagingItems()
    val allLogs by viewModel.allLogs.collectAsState()
    val logsQuery by viewModel.logsQuery.collectAsState()
    val logsType by viewModel.logsTypeFilter.collectAsState()
    val importPreview by viewModel.importPreview.collectAsState()
    val pendingRestore by viewModel.pendingRestorePayload.collectAsState()
    val activeCustomers by viewModel.activeCustomers.collectAsState()
    val debtCustomers by viewModel.debtCustomers.collectAsState()
    val bankCards by viewModel.bankCards.collectAsState()
    val invoices by viewModel.invoices.collectAsState()

    var smsInitialTab by rememberSaveable { mutableIntStateOf(0) }
    var pendingExportSelected by rememberSaveable { mutableStateOf(false) }
    var pendingSmsRequest by remember { mutableStateOf<PendingSmsRequest?>(null) }

    fun sendSmsWithSimChoice(phone: String, body: String, onSuccess: () -> Unit) {
        if (prefs.preferredSimSlot == -1) {
            pendingSmsRequest = PendingSmsRequest(phone, body, onSuccess)
        } else {
            val ok = MainViewModel.openSmsComposer(context, phone, body, prefs.preferredSimSlot)
            if (ok) {
                onSuccess()
            } else {
                viewModel.emitMessage(s.noSmsAppError)
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // SAF launchers (zero storage permissions needed!)
    val importExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.previewImport(context, uri, errorMsg = s.invalidExcel)
        }
    }

    val exportExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            val ids = if (pendingExportSelected) selectedIds else null
            pendingExportSelected = false
            viewModel.exportExcel(
                context = context,
                uri = uri,
                onlySelectedIds = ids,
                isPersian = s.isPersian,
                successMsg = s.exportSuccess
            )
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.createBackup(context, uri, successMsg = s.backupCreated)
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.loadAndValidateBackup(context, uri, invalidMsg = s.invalidBackup)
        }
    }

    val tabs = listOf(
        NavTab(Routes.DASHBOARD, Icons.Rounded.Dashboard, s.navDashboard),
        NavTab(Routes.CUSTOMERS, Icons.Rounded.People, s.navCustomers),
        NavTab(Routes.GROUPS, Icons.Rounded.Groups, s.navGroups),
        NavTab(Routes.SMS, Icons.Rounded.Sms, s.navSms),
        NavTab(Routes.SETTINGS, Icons.Rounded.Settings, s.navSettings)
    )
    val showBottomBar = currentRoute in tabs.map { it.route }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(Routes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                ClientoFloatingBottomBar(
                    tabs = tabs,
                    currentRoute = currentRoute,
                    onSelectTab = ::navigateToTab
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            NavHost(navController = navController, startDestination = Routes.DASHBOARD) {
                composable(Routes.DASHBOARD) {
                    DashboardScreen(
                        stats = stats,
                        groups = groups,
                        recentLogs = recentLogs,
                        currency = prefs.currency,
                        onAddCustomer = { navController.navigate(Routes.customerNewRoute()) },
                        onImportExcel = {
                            importExcelLauncher.launch(
                                arrayOf(
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "application/csv",
                                    "text/plain",
                                    "application/octet-stream"
                                )
                            )
                        },
                        onExportExcel = {
                            pendingExportSelected = false
                            exportExcelLauncher.launch("cliento-customers.xlsx")
                        },
                        onOpenSms = {
                            smsInitialTab = 0
                            navigateToTab(Routes.SMS)
                        },
                        onOpenGroup = { gid ->
                            viewModel.applyQuickFilter(groupId = gid)
                            navigateToTab(Routes.CUSTOMERS)
                        },
                        onOpenHistory = { navController.navigate(Routes.HISTORY) },
                        onFilterPurchased = {
                            viewModel.applyQuickFilter(purchaseStatus = PurchaseStatus.PURCHASED)
                            navigateToTab(Routes.CUSTOMERS)
                        },
                        onFilterNotPurchased = {
                            viewModel.applyQuickFilter(purchaseStatus = PurchaseStatus.NOT_PURCHASED)
                            navigateToTab(Routes.CUSTOMERS)
                        },
                        onOpenDebts = {
                            navController.navigate(Routes.DEBTS)
                        },
                        onOpenInvoices = {
                            navController.navigate(Routes.INVOICES)
                        }
                    )
                }

                composable(Routes.INVOICES) {
                    InvoicesScreen(
                        invoices = invoices,
                        bankCards = bankCards,
                        activeCustomers = activeCustomers,
                        currency = prefs.currency,
                        onBack = { navController.popBackStack() },
                        onSaveCard = viewModel::saveBankCard,
                        onSetDefaultCard = viewModel::setDefaultBankCard,
                        onDeleteCard = viewModel::deleteBankCard,
                        onSaveInvoice = viewModel::saveInvoice,
                        onDeleteInvoice = viewModel::deleteInvoice,
                        onNotify = viewModel::emitMessage
                    )
                }

                composable(Routes.DEBTS) {
                    DebtsScreen(
                        debtCustomers = debtCustomers,
                        activeCustomers = activeCustomers,
                        currency = prefs.currency,
                        onBack = { navController.popBackStack() },
                        onOpenDetail = { id -> navController.navigate("customer/detail/$id") },
                        onSaveDebt = { cid, amount, note, subs ->
                            viewModel.setCustomerDebt(cid, amount, note, subs)
                            viewModel.emitMessage(
                                if (s.isPersian) "بدهی با موفقیت ثبت شد." else "Debt saved successfully."
                            )
                        },
                        onClearDebt = { cid ->
                            viewModel.clearCustomerDebt(cid)
                            viewModel.emitMessage(
                                if (s.isPersian) "بدهی با موفقیت تسویه شد." else "Debt marked as paid."
                            )
                        },
                        onSendReminderSms = { item ->
                            val subs = item.debtSubscriptionsLabel()
                            val reminderBody = "سلام وقت بخیر یادآوری واریزی ($subs) 🙏🌹"
                            sendSmsWithSimChoice(item.customer.phoneNumber, reminderBody) {
                                viewModel.recordSmsPrepared(1, "Debt reminder SMS for $subs")
                            }
                        }
                    )
                }

                composable(Routes.CUSTOMERS) {
                    CustomersScreen(
                        pagedItems = pagedCustomers,
                        filter = filter,
                        selectedIds = selectedIds,
                        viewMode = prefs.viewMode,
                        currency = prefs.currency,
                        groups = groups,
                        tags = tags,
                        subscriptions = subscriptions,
                        onSearchChange = viewModel::updateSearchQuery,
                        onUpdateFilter = viewModel::updateFilter,
                        onClearFilters = viewModel::clearFilters,
                        onToggleViewMode = {
                            val next = if (prefs.viewMode == CustomerViewMode.MODERN_CARDS) {
                                CustomerViewMode.COMPACT_LIST
                            } else CustomerViewMode.MODERN_CARDS
                            viewModel.setViewMode(next)
                        },
                        onToggleSelect = viewModel::toggleSelection,
                        onClearSelection = viewModel::clearSelection,
                        onAddCustomer = { navController.navigate(Routes.customerNewRoute()) },
                        onOpenDetail = { id -> navController.navigate("customer/detail/$id") },
                        onEditCustomer = { id -> navController.navigate("customer/edit/$id") },
                        onQuickSms = { item ->
                            val label = item.customer.fullName.ifBlank { item.customer.subscriptionName }
                            sendSmsWithSimChoice(item.customer.phoneNumber, "") {
                                viewModel.recordSmsPrepared(1, "Quick SMS for $label")
                            }
                        },
                        onDebtReminderSms = { item ->
                            val subs = item.debtSubscriptionsLabel()
                            val reminderBody = "سلام وقت بخیر یادآوری واریزی ($subs) 🙏🌹"
                            sendSmsWithSimChoice(item.customer.phoneNumber, reminderBody) {
                                viewModel.recordSmsPrepared(1, "Debt reminder SMS for $subs")
                            }
                        },
                        onBulkSms = {
                            viewModel.loadBulkSmsFromIds(selectedIds)
                            viewModel.clearSelection()
                            smsInitialTab = 1
                            navigateToTab(Routes.SMS)
                        },
                        onBulkExport = {
                            pendingExportSelected = true
                            exportExcelLauncher.launch("cliento-selected.xlsx")
                        },
                        onBulkDelete = viewModel::softDeleteSelected,
                        onBulkRestore = viewModel::restoreSelected,
                        onBulkPermanentDelete = viewModel::permanentDeleteSelected,
                        onBulkAddGroup = viewModel::bulkAddToGroup,
                        onBulkRemoveGroup = viewModel::bulkRemoveFromGroup,
                        onBulkAddTag = viewModel::bulkAddTag,
                        onBulkRemoveTag = viewModel::bulkRemoveTag
                    )
                }

                composable(Routes.GROUPS) {
                    GroupsScreen(
                        stats = stats,
                        groups = groups,
                        tags = tags,
                        onOpenPurchased = {
                            viewModel.applyQuickFilter(purchaseStatus = PurchaseStatus.PURCHASED)
                            navigateToTab(Routes.CUSTOMERS)
                        },
                        onOpenNotPurchased = {
                            viewModel.applyQuickFilter(purchaseStatus = PurchaseStatus.NOT_PURCHASED)
                            navigateToTab(Routes.CUSTOMERS)
                        },
                        onOpenNoMessages = {
                            viewModel.applyQuickFilter(onlyNoMessages = true)
                            navigateToTab(Routes.CUSTOMERS)
                        },
                        onOpenRecentActive = {
                            val thirtyDaysAgo = System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L
                            viewModel.applyQuickFilter(lastMessageFrom = thirtyDaysAgo)
                            navigateToTab(Routes.CUSTOMERS)
                        },
                        onOpenTrash = {
                            viewModel.applyQuickFilter(onlyDeleted = true)
                            navigateToTab(Routes.CUSTOMERS)
                        },
                        onOpenGroup = { gid ->
                            viewModel.applyQuickFilter(groupId = gid)
                            navigateToTab(Routes.CUSTOMERS)
                        },
                        onOpenTag = { tid ->
                            viewModel.applyQuickFilter(tagId = tid)
                            navigateToTab(Routes.CUSTOMERS)
                        },
                        onSaveGroup = viewModel::saveGroup,
                        onDeleteGroup = viewModel::deleteGroup,
                        onSaveTag = viewModel::saveTag,
                        onDeleteTag = viewModel::deleteTag
                    )
                }

                composable(Routes.SMS) {
                    SmsScreen(
                        groups = groups,
                        templates = templates,
                        bulkRecipients = bulkRecipients,
                        initialTab = smsInitialTab,
                        onLoadBulkByGroup = viewModel::loadBulkSmsByGroup,
                        onLoadBulkByStatus = viewModel::loadBulkSmsByStatus,
                        onClearBulk = viewModel::clearBulkSmsRecipients,
                        onRecordPrepared = viewModel::recordSmsPrepared,
                        onConfirmSent = viewModel::confirmSmsSent,
                        onSaveTemplate = viewModel::saveTemplate,
                        onDeleteTemplate = viewModel::deleteTemplate,
                        onSearchCustomers = { q -> viewModel.repository.searchCustomersForSms(q) },
                        onNotify = viewModel::emitMessage,
                        onOpenSmsWithSim = ::sendSmsWithSimChoice
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        prefs = prefs,
                        onSetLanguage = viewModel::setLanguage,
                        onSetTheme = viewModel::setThemeMode,
                        onSetCurrency = viewModel::setCurrency,
                        onSetViewMode = viewModel::setViewMode,
                        onSetPreferredSimSlot = viewModel::setPreferredSimSlot,
                        onToggleAppLock = onToggleAppLock,
                        onImportExcel = {
                            importExcelLauncher.launch(
                                arrayOf(
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "application/csv",
                                    "text/plain",
                                    "application/octet-stream"
                                )
                            )
                        },
                        onExportExcel = {
                            pendingExportSelected = false
                            exportExcelLauncher.launch("cliento-customers.xlsx")
                        },
                        onCreateBackup = {
                            createBackupLauncher.launch("cliento-backup.json")
                        },
                        onRestoreBackup = {
                            restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onOpenHistory = { navController.navigate(Routes.HISTORY) }
                    )
                }

                composable(Routes.HISTORY) {
                    OperationHistoryScreen(
                        logs = allLogs,
                        query = logsQuery,
                        selectedType = logsType,
                        onQueryChange = viewModel::updateLogsQuery,
                        onTypeChange = viewModel::updateLogsType,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.CUSTOMER_NEW,
                    arguments = listOf(
                        navArgument("phone") { type = NavType.StringType; defaultValue = "" },
                        navArgument("sub") { type = NavType.StringType; defaultValue = "" }
                    )
                ) { entry ->
                    val prefillPhone = entry.arguments?.getString("phone").orEmpty()
                    val prefillSub = entry.arguments?.getString("sub").orEmpty()
                    CustomerEditorScreen(
                        customerId = null,
                        initialPhone = prefillPhone,
                        initialSubscription = prefillSub,
                        repository = viewModel.repository,
                        groups = groups,
                        tags = tags,
                        currency = prefs.currency,
                        onBack = { navController.popBackStack() },
                        onSaved = {
                            viewModel.emitMessage(s.savedSuccessfully)
                            navController.popBackStack()
                        }
                    )
                }

                composable(
                    route = Routes.CUSTOMER_EDIT,
                    arguments = listOf(navArgument("id") { type = NavType.LongType })
                ) { entry ->
                    val id = entry.arguments?.getLong("id")
                    CustomerEditorScreen(
                        customerId = id,
                        repository = viewModel.repository,
                        groups = groups,
                        tags = tags,
                        currency = prefs.currency,
                        onBack = { navController.popBackStack() },
                        onSaved = {
                            viewModel.emitMessage(s.savedSuccessfully)
                            navController.popBackStack()
                        }
                    )
                }

                composable(
                    route = Routes.CUSTOMER_DETAIL,
                    arguments = listOf(navArgument("id") { type = NavType.LongType })
                ) { entry ->
                    val id = entry.arguments?.getLong("id") ?: 0L
                    CustomerDetailScreen(
                        customerId = id,
                        repository = viewModel.repository,
                        currency = prefs.currency,
                        onBack = { navController.popBackStack() },
                        onEdit = { cid -> navController.navigate("customer/edit/$cid") },
                        onSendSms = { item ->
                            val label = item.customer.fullName.ifBlank { item.customer.subscriptionName }
                            sendSmsWithSimChoice(item.customer.phoneNumber, "") {
                                viewModel.recordSmsPrepared(1, "SMS opened for $label")
                            }
                        },
                        onDebtReminderSms = { item ->
                            val subs = item.debtSubscriptionsLabel()
                            val reminderBody = "سلام وقت بخیر یادآوری واریزی ($subs) 🙏🌹"
                            sendSmsWithSimChoice(item.customer.phoneNumber, reminderBody) {
                                viewModel.recordSmsPrepared(1, "Debt reminder SMS for $subs")
                            }
                        },
                        onClearDebt = { cid ->
                            viewModel.clearCustomerDebt(cid)
                            viewModel.emitMessage(if (s.isPersian) "بدهی با موفقیت تسویه شد." else "Debt marked as paid.")
                        },
                        onMarkMessageSent = { cid, details ->
                            viewModel.confirmSmsSent(listOf(cid), details)
                            viewModel.emitMessage(s.messageSentRecorded)
                        },
                        onSoftDelete = viewModel::softDeleteCustomer,
                        onRestore = viewModel::restoreCustomer,
                        onPermanentDelete = viewModel::permanentDeleteCustomer
                    )
                }
            }
        }
    }

    // Excel Import Preview Dialog
    importPreview?.let { preview ->
        var strategy by remember { mutableStateOf(DuplicateImportStrategy.SKIP) }
        AlertDialog(
            onDismissRequest = viewModel::dismissImportPreview,
            title = { Text(s.importPreviewTitle) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        DigitUtils.localizeDigits(
                            "${s.newRows}: ${preview.validNewRows.size} | ${s.duplicateRows}: ${preview.duplicateDbRows.size} | ${s.errorRows}: ${preview.errorRows.size}",
                            s.isPersian
                        ),
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (preview.duplicateDbRows.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(s.duplicateStrategy, style = MaterialTheme.typography.labelLarge)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = strategy == DuplicateImportStrategy.SKIP,
                                onClick = { strategy = DuplicateImportStrategy.SKIP }
                            )
                            Text(s.skipDuplicates)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = strategy == DuplicateImportStrategy.UPDATE,
                                onClick = { strategy = DuplicateImportStrategy.UPDATE }
                            )
                            Text(s.updateDuplicates)
                        }
                    }
                    if (preview.errorRows.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(s.errorRows, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                        preview.errorRows.take(8).forEach { row ->
                            Text(
                                text = "#${row.rowNumber}: ${row.error}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.applyImport(strategy, s.importDone) },
                    enabled = preview.validNewRows.isNotEmpty() || (preview.duplicateDbRows.isNotEmpty() && strategy == DuplicateImportStrategy.UPDATE)
                ) { Text(s.startImport) }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissImportPreview) { Text(s.cancel) }
            }
        )
    }

    // Backup Restore Confirmation Dialog
    pendingRestore?.let { payload ->
        AlertDialog(
            onDismissRequest = viewModel::dismissRestoreDialog,
            title = { Text(s.backupRestoreTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(s.backupRestoreConfirm)
                    Text(
                        DigitUtils.localizeDigits(
                            "${s.totalCustomers}: ${payload.customers.size} | ${s.navGroups}: ${payload.groups.size} | ${s.tagsTab}: ${payload.tags.size}",
                            s.isPersian
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.confirmRestore(s.backupRestored) }) {
                    Text(s.restore)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissRestoreDialog) { Text(s.cancel) }
            }
        )
    }

    // One-time SIM Selection Dialog for SMS
    pendingSmsRequest?.let { req ->
        var chosenSlot by remember { mutableIntStateOf(2) }
        AlertDialog(
            onDismissRequest = { pendingSmsRequest = null },
            title = {
                Text(
                    text = if (s.isPersian) "انتخاب سیم‌کارت ارسال پیامک" else "Select SIM Card for SMS",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (s.isPersian) {
                            "برای جلوگیری از تغییر خودکار سیم‌کارت در Google Messages، گزینه «حفظ سیم قبلی / پیش‌فرض» پیشنهاد می‌شود. بعداً از تنظیمات قابل تغییر است."
                        } else {
                            "To avoid unexpected SIM switching in Google Messages, 'Keep Thread / Default' is recommended. Changeable anytime in Settings."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf(
                        2 to (if (s.isPersian) "حفظ سیم قبلی / پیش‌فرض گوشی (پیشنهادی)" else "Keep Thread / Default (Recommended)"),
                        0 to (if (s.isPersian) "سیم‌کارت 1" else "SIM 1"),
                        1 to (if (s.isPersian) "سیم‌کارت 2" else "SIM 2")
                    ).forEach { (slot, label) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (chosenSlot == slot) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (chosenSlot == slot) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { chosenSlot = slot }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = chosenSlot == slot,
                                    onClick = { chosenSlot = slot }
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (chosenSlot == slot) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setPreferredSimSlot(chosenSlot)
                        pendingSmsRequest = null
                        val ok = MainViewModel.openSmsComposer(context, req.phone, req.body, chosenSlot)
                        if (ok) {
                            req.onSuccess()
                        } else {
                            viewModel.emitMessage(s.noSmsAppError)
                        }
                    }
                ) {
                    Text(s.confirm)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingSmsRequest = null }) { Text(s.cancel) }
            }
        )
    }
}

@Composable
private fun ClientoFloatingBottomBar(
    tabs: List<NavTab>,
    currentRoute: String?,
    onSelectTab: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        label = "navContent"
                    )
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
                        } else {
                            Color.Transparent
                        },
                        label = "navPill"
                    )
                    val interactionSource = remember { MutableInteractionSource() }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(pillColor)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onSelectTab(tab.route) }
                            )
                            .padding(vertical = 7.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = contentColor,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = tab.label,
                            color = contentColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
