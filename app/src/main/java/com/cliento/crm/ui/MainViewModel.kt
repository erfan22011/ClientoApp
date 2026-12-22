package com.cliento.crm.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.cliento.crm.core.util.PhoneNormalizer
import com.cliento.crm.data.io.BackupPayload
import com.cliento.crm.data.io.BackupValidationResult
import com.cliento.crm.data.io.DuplicateImportStrategy
import com.cliento.crm.data.io.ImportPreview
import com.cliento.crm.data.local.BankCardEntity
import com.cliento.crm.data.local.CustomerFilter
import com.cliento.crm.data.local.CustomerWithRelations
import com.cliento.crm.data.local.DashboardStats
import com.cliento.crm.data.local.GroupEntity
import com.cliento.crm.data.local.GroupWithCount
import com.cliento.crm.data.local.InvoiceEntity
import com.cliento.crm.data.local.OperationLogEntity
import com.cliento.crm.data.local.OperationType
import com.cliento.crm.data.local.PurchaseStatus
import com.cliento.crm.data.local.SmsTemplateEntity
import com.cliento.crm.data.local.TagEntity
import com.cliento.crm.data.local.TagWithCount
import com.cliento.crm.data.preferences.AppLanguage
import com.cliento.crm.data.preferences.CurrencyUnit
import com.cliento.crm.data.preferences.CustomerViewMode
import com.cliento.crm.data.preferences.PreferencesRepository
import com.cliento.crm.data.preferences.ThemeMode
import com.cliento.crm.data.preferences.UserPreferences
import com.cliento.crm.data.repository.ClientoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MainViewModel(
    val repository: ClientoRepository,
    private val prefsRepository: PreferencesRepository
) : ViewModel() {

    private val _preferencesLoaded = MutableStateFlow(false)
    val preferencesLoaded: StateFlow<Boolean> = _preferencesLoaded.asStateFlow()

    // Persists across Home button / app switching / rotation until the app process is closed.
    private val _isSessionUnlocked = MutableStateFlow(false)
    val isSessionUnlocked: StateFlow<Boolean> = _isSessionUnlocked.asStateFlow()

    fun markSessionUnlocked() {
        _isSessionUnlocked.value = true
    }

    val preferences: StateFlow<UserPreferences> = prefsRepository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UserPreferences()
    )

    init {
        viewModelScope.launch {
            prefsRepository.preferences.collect {
                _preferencesLoaded.value = true
            }
        }
    }

    val dashboardStats: StateFlow<DashboardStats> = repository.observeDashboardStats().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardStats()
    )

    val groups: StateFlow<List<GroupWithCount>> = repository.observeGroupsWithCount().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val tags: StateFlow<List<TagWithCount>> = repository.observeTagsWithCount().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val subscriptionNames: StateFlow<List<String>> = repository.observeSubscriptionNames().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val activeCustomers: StateFlow<List<CustomerWithRelations>> = repository.observeAllActiveCustomers().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val debtCustomers: StateFlow<List<CustomerWithRelations>> = repository.observeDebtCustomers().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val bankCards: StateFlow<List<BankCardEntity>> = repository.observeBankCards().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val invoices: StateFlow<List<InvoiceEntity>> = repository.observeInvoices().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val smsTemplates: StateFlow<List<SmsTemplateEntity>> = repository.observeSmsTemplates().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val recentLogs: StateFlow<List<OperationLogEntity>> = repository.observeRecentLogs(8).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _customerFilter = MutableStateFlow(CustomerFilter())
    val customerFilter: StateFlow<CustomerFilter> = _customerFilter.asStateFlow()

    val pagedCustomers: Flow<PagingData<CustomerWithRelations>> = _customerFilter
        .debounce(100)
        .flatMapLatest { filter -> repository.pagedCustomers(filter) }
        .cachedIn(viewModelScope)

    private val _selectedCustomerIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedCustomerIds: StateFlow<Set<Long>> = _selectedCustomerIds.asStateFlow()

    private val _bulkSmsRecipients = MutableStateFlow<List<CustomerWithRelations>>(emptyList())
    val bulkSmsRecipients: StateFlow<List<CustomerWithRelations>> = _bulkSmsRecipients.asStateFlow()

    private val _logsQuery = MutableStateFlow("")
    val logsQuery: StateFlow<String> = _logsQuery.asStateFlow()

    private val _logsTypeFilter = MutableStateFlow<OperationType?>(null)
    val logsTypeFilter: StateFlow<OperationType?> = _logsTypeFilter.asStateFlow()

    val allLogs: StateFlow<List<OperationLogEntity>> = _logsQuery
        .debounce(150)
        .flatMapLatest { q ->
            _logsTypeFilter.flatMapLatest { type ->
                repository.observeLogs(q, type)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _importPreview = MutableStateFlow<ImportPreview?>(null)
    val importPreview: StateFlow<ImportPreview?> = _importPreview.asStateFlow()

    private val _pendingRestorePayload = MutableStateFlow<BackupPayload?>(null)
    val pendingRestorePayload: StateFlow<BackupPayload?> = _pendingRestorePayload.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    // ---- Filter & Search ----

    fun updateSearchQuery(query: String) {
        _customerFilter.update { it.copy(query = query) }
    }

    fun updateFilter(transform: (CustomerFilter) -> CustomerFilter) {
        _customerFilter.update(transform)
        _selectedCustomerIds.value = emptySet()
    }

    fun clearFilters() {
        _customerFilter.update { it.clearFilters() }
    }

    fun applyQuickFilter(
        purchaseStatus: PurchaseStatus? = null,
        groupId: Long? = null,
        tagId: Long? = null,
        onlyNoMessages: Boolean = false,
        onlyDeleted: Boolean = false,
        onlyWithDebt: Boolean = false,
        lastMessageFrom: Long? = null
    ) {
        _customerFilter.value = CustomerFilter(
            purchaseStatus = purchaseStatus,
            groupId = groupId,
            tagIds = if (tagId != null) setOf(tagId) else emptySet(),
            onlyNoMessages = onlyNoMessages,
            onlyDeleted = onlyDeleted,
            onlyWithDebt = onlyWithDebt,
            lastMessageFrom = lastMessageFrom
        )
        _selectedCustomerIds.value = emptySet()
    }

    fun setCustomerDebt(
        id: Long,
        debtAmount: Long,
        debtNote: String,
        debtSubscriptions: List<String>
    ) = viewModelScope.launch {
        repository.setCustomerDebt(id, debtAmount, debtNote, debtSubscriptions)
    }

    fun clearCustomerDebt(id: Long) = viewModelScope.launch {
        repository.clearCustomerDebt(id)
    }

    // ---- Bank Cards & Invoices ----

    fun saveBankCard(
        id: Long? = null,
        cardNumber: String,
        holderName: String,
        bankName: String,
        isDefault: Boolean,
        onResult: (Result<Long>) -> Unit
    ) = viewModelScope.launch {
        onResult(repository.saveBankCard(id, cardNumber, holderName, bankName, isDefault))
    }

    fun setDefaultBankCard(cardId: Long) = viewModelScope.launch {
        repository.setDefaultBankCard(cardId)
    }

    fun deleteBankCard(card: BankCardEntity) = viewModelScope.launch {
        repository.deleteBankCard(card)
    }

    fun saveInvoice(invoice: InvoiceEntity, onSaved: (Long) -> Unit = {}) = viewModelScope.launch {
        val id = repository.saveInvoice(invoice)
        onSaved(id)
    }

    fun deleteInvoice(invoice: InvoiceEntity) = viewModelScope.launch {
        repository.deleteInvoice(invoice)
    }

    // ---- Multi-select ----

    fun toggleSelection(id: Long) {
        _selectedCustomerIds.update { current ->
            if (id in current) current - id else current + id
        }
    }

    fun clearSelection() {
        _selectedCustomerIds.value = emptySet()
    }

    // ---- Preferences ----

    fun setLanguage(language: AppLanguage) = viewModelScope.launch {
        prefsRepository.setLanguage(language)
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        prefsRepository.setThemeMode(mode)
    }

    fun setViewMode(mode: CustomerViewMode) = viewModelScope.launch {
        prefsRepository.setViewMode(mode)
    }

    fun setCurrency(currency: CurrencyUnit) = viewModelScope.launch {
        prefsRepository.setCurrency(currency)
    }

    fun setAppLockEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepository.setAppLockEnabled(enabled)
    }

    fun setPreferredSimSlot(slot: Int) = viewModelScope.launch {
        prefsRepository.setPreferredSimSlot(slot)
    }

    // ---- Customer Operations ----

    fun softDeleteSelected() = viewModelScope.launch {
        val ids = _selectedCustomerIds.value
        if (ids.isEmpty()) return@launch
        repository.softDeleteCustomers(ids)
        _selectedCustomerIds.value = emptySet()
    }

    fun restoreSelected() = viewModelScope.launch {
        val ids = _selectedCustomerIds.value
        if (ids.isEmpty()) return@launch
        repository.restoreCustomers(ids)
        _selectedCustomerIds.value = emptySet()
    }

    fun permanentDeleteSelected() = viewModelScope.launch {
        val ids = _selectedCustomerIds.value
        if (ids.isEmpty()) return@launch
        repository.permanentDeleteCustomers(ids)
        _selectedCustomerIds.value = emptySet()
    }

    fun softDeleteCustomer(id: Long) = viewModelScope.launch {
        repository.softDeleteCustomers(listOf(id))
    }

    fun restoreCustomer(id: Long) = viewModelScope.launch {
        repository.restoreCustomers(listOf(id))
    }

    fun permanentDeleteCustomer(id: Long) = viewModelScope.launch {
        repository.permanentDeleteCustomers(listOf(id))
    }

    fun bulkAddToGroup(groupId: Long) = viewModelScope.launch {
        val ids = _selectedCustomerIds.value
        repository.bulkAddCustomersToGroup(ids, groupId)
        _selectedCustomerIds.value = emptySet()
    }

    fun bulkRemoveFromGroup(groupId: Long) = viewModelScope.launch {
        val ids = _selectedCustomerIds.value
        repository.bulkRemoveCustomersFromGroup(ids, groupId)
        _selectedCustomerIds.value = emptySet()
    }

    fun bulkAddTag(tagId: Long) = viewModelScope.launch {
        val ids = _selectedCustomerIds.value
        repository.bulkAddTagToCustomers(ids, tagId)
        _selectedCustomerIds.value = emptySet()
    }

    fun bulkRemoveTag(tagId: Long) = viewModelScope.launch {
        val ids = _selectedCustomerIds.value
        repository.bulkRemoveTagFromCustomers(ids, tagId)
        _selectedCustomerIds.value = emptySet()
    }

    // ---- Groups & Tags ----

    fun saveGroup(id: Long? = null, name: String, description: String, colorHex: String, onResult: (Result<Long>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.saveGroup(id, name, description, colorHex))
        }
    }

    fun deleteGroup(group: GroupEntity) = viewModelScope.launch {
        repository.deleteGroup(group)
    }

    fun saveTag(id: Long? = null, name: String, colorHex: String, onResult: (Result<Long>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.saveTag(id, name, colorHex))
        }
    }

    fun deleteTag(tag: TagEntity) = viewModelScope.launch {
        repository.deleteTag(tag)
    }

    // ---- SMS ----

    fun loadBulkSmsFromIds(ids: Collection<Long>) = viewModelScope.launch {
        val list = repository.getCustomersByIds(ids)
        _bulkSmsRecipients.value = list
        if (list.isNotEmpty()) {
            repository.recordSmsPrepared(list.size, "Bulk SMS queue prepared from selection")
        }
    }

    fun loadBulkSmsByGroup(groupId: Long) = viewModelScope.launch {
        val list = repository.getCustomersByFilter(CustomerFilter(groupId = groupId))
        _bulkSmsRecipients.value = list
        if (list.isNotEmpty()) {
            repository.recordSmsPrepared(list.size, "Bulk SMS queue prepared from group #$groupId")
        }
    }

    fun loadBulkSmsByStatus(status: PurchaseStatus) = viewModelScope.launch {
        val list = repository.getCustomersByFilter(CustomerFilter(purchaseStatus = status))
        _bulkSmsRecipients.value = list
        if (list.isNotEmpty()) {
            repository.recordSmsPrepared(list.size, "Bulk SMS queue prepared by status ${status.name}")
        }
    }

    fun clearBulkSmsRecipients() {
        _bulkSmsRecipients.value = emptyList()
    }

    fun confirmSmsSent(customerIds: Collection<Long>, previewText: String) = viewModelScope.launch {
        repository.confirmManualSmsSent(customerIds, previewText)
    }

    fun saveTemplate(id: Long? = null, title: String, body: String) = viewModelScope.launch {
        repository.saveSmsTemplate(id, title, body)
    }

    fun deleteTemplate(template: SmsTemplateEntity) = viewModelScope.launch {
        repository.deleteSmsTemplate(template)
    }

    fun recordSmsPrepared(count: Int, details: String) = viewModelScope.launch {
        repository.recordSmsPrepared(count, details)
    }

    // ---- Logs ----

    fun updateLogsQuery(query: String) {
        _logsQuery.value = query
    }

    fun updateLogsType(type: OperationType?) {
        _logsTypeFilter.value = type
    }

    // ---- Excel & Backup ----

    fun previewImport(context: Context, uri: Uri, errorMsg: String) = viewModelScope.launch {
        runCatching {
            withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    repository.previewExcelImport(stream).getOrThrow()
                } ?: throw IllegalStateException("Cannot open file")
            }
        }.onSuccess { preview ->
            _importPreview.value = preview
        }.onFailure { err ->
            _messages.tryEmit(err.message ?: errorMsg)
        }
    }

    fun dismissImportPreview() {
        _importPreview.value = null
    }

    fun applyImport(strategy: DuplicateImportStrategy, formatSummary: (Int, Int, Int, Int) -> String) {
        val preview = _importPreview.value ?: return
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    repository.applyExcelImport(preview, strategy)
                }
            }.onSuccess { summary ->
                _importPreview.value = null
                _messages.tryEmit(formatSummary(summary.insertedCount, summary.updatedCount, summary.skippedCount, summary.errorCount))
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Import failed")
            }
        }
    }

    fun exportExcel(
        context: Context,
        uri: Uri,
        onlySelectedIds: Collection<Long>? = null,
        isPersian: Boolean,
        successMsg: (Int) -> String
    ) = viewModelScope.launch {
        runCatching {
            withContext(Dispatchers.IO) {
                val list = if (!onlySelectedIds.isNullOrEmpty()) {
                    repository.getCustomersByIds(onlySelectedIds)
                } else {
                    repository.getCustomersByFilter(CustomerFilter())
                }
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    repository.exportCustomersToExcel(list, stream, isPersian).getOrThrow()
                } ?: throw IllegalStateException("Cannot write file")
            }
        }.onSuccess { count ->
            _messages.tryEmit(successMsg(count))
        }.onFailure { err ->
            _messages.tryEmit(err.message ?: "Export failed")
        }
    }

    fun createBackup(context: Context, uri: Uri, successMsg: String) = viewModelScope.launch {
        runCatching {
            withContext(Dispatchers.IO) {
                val content = repository.createBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(content.toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("Cannot write backup file")
            }
        }.onSuccess {
            _messages.tryEmit(successMsg)
        }.onFailure { err ->
            _messages.tryEmit(err.message ?: "Backup failed")
        }
    }

    fun loadAndValidateBackup(context: Context, uri: Uri, invalidMsg: String) = viewModelScope.launch {
        runCatching {
            withContext(Dispatchers.IO) {
                val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                    readBoundedUtf8(stream, MAX_BACKUP_BYTES)
                } ?: throw IllegalStateException(invalidMsg)
                repository.validateBackupJson(raw)
            }
        }.onSuccess { result ->
            when (result) {
                is BackupValidationResult.Valid -> _pendingRestorePayload.value = result.payload
                is BackupValidationResult.Invalid -> _messages.tryEmit("$invalidMsg (${result.reason})")
            }
        }.onFailure {
            _messages.tryEmit(invalidMsg)
        }
    }

    fun dismissRestoreDialog() {
        _pendingRestorePayload.value = null
    }

    fun confirmRestore(successMsg: String) {
        val payload = _pendingRestorePayload.value ?: return
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    repository.restoreBackup(payload)
                }
            }.onSuccess {
                _pendingRestorePayload.value = null
                _messages.tryEmit(successMsg)
            }.onFailure { err ->
                _pendingRestorePayload.value = null
                _messages.tryEmit(err.message ?: "Restore failed")
            }
        }
    }

    fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    private fun readBoundedUtf8(input: InputStream, maxBytes: Int): String {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("Backup file exceeds maximum safe size.")
            }
            out.write(buffer, 0, read)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    companion object {
        private const val MAX_BACKUP_BYTES = 25 * 1024 * 1024 // 25 MB safe limit
        fun openSmsComposer(context: Context, phoneRaw: String, body: String, simSlot: Int = 2): Boolean {
            val phone = PhoneNormalizer.forSmsUri(phoneRaw)
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:$phone")
                putExtra("sms_body", body)
                // Only attach non-forcing OEM slot extras when the user explicitly selects SIM 1 or SIM 2.
                // When simSlot == 2 (System Default / Keep Thread SIM), pass ZERO slot extras so Google Messages
                // strictly keeps the SIM already used in that conversation or the user's Android default SMS SIM.
                if (simSlot == 0 || simSlot == 1) {
                    putExtra("sim_slot", simSlot)
                    putExtra("com.android.phone.extra.slot", simSlot)
                    putExtra("android.telephony.extra.SLOT_INDEX", simSlot)
                    putExtra("simnum", simSlot + 1)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                context.startActivity(intent)
                true
            } catch (_: Exception) {
                false
            }
        }

        fun factory(repository: ClientoRepository, prefsRepository: PreferencesRepository): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(repository, prefsRepository) as T
                }
            }
        }
    }
}
