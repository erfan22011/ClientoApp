package com.cliento.crm.ui.screens

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cliento.crm.data.preferences.AppLanguage
import com.cliento.crm.data.preferences.CurrencyUnit
import com.cliento.crm.data.preferences.CustomerViewMode
import com.cliento.crm.data.preferences.ThemeMode
import com.cliento.crm.data.preferences.UserPreferences
import com.cliento.crm.ui.i18n.LocalStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetCurrency: (CurrencyUnit) -> Unit,
    onSetViewMode: (CustomerViewMode) -> Unit,
    onSetPreferredSimSlot: (Int) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onImportExcel: () -> Unit,
    onExportExcel: () -> Unit,
    onCreateBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Text(s.appearanceAndLanguage, style = MaterialTheme.typography.titleMedium) }
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(s.language, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.language == AppLanguage.PERSIAN,
                            onClick = { onSetLanguage(AppLanguage.PERSIAN) },
                            label = { Text(s.persian) }
                        )
                        FilterChip(
                            selected = prefs.language == AppLanguage.ENGLISH,
                            onClick = { onSetLanguage(AppLanguage.ENGLISH) },
                            label = { Text(s.english) }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(s.theme, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.themeMode == ThemeMode.SYSTEM,
                            onClick = { onSetTheme(ThemeMode.SYSTEM) },
                            label = { Text(s.themeSystem) }
                        )
                        FilterChip(
                            selected = prefs.themeMode == ThemeMode.LIGHT,
                            onClick = { onSetTheme(ThemeMode.LIGHT) },
                            label = { Text(s.themeLight) }
                        )
                        FilterChip(
                            selected = prefs.themeMode == ThemeMode.DARK,
                            onClick = { onSetTheme(ThemeMode.DARK) },
                            label = { Text(s.themeDark) }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(s.currency, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.currency == CurrencyUnit.TOMAN,
                            onClick = { onSetCurrency(CurrencyUnit.TOMAN) },
                            label = { Text(s.toman) }
                        )
                        FilterChip(
                            selected = prefs.currency == CurrencyUnit.RIAL,
                            onClick = { onSetCurrency(CurrencyUnit.RIAL) },
                            label = { Text(s.rial) }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(s.defaultViewMode, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.viewMode == CustomerViewMode.MODERN_CARDS,
                            onClick = { onSetViewMode(CustomerViewMode.MODERN_CARDS) },
                            label = { Text(s.viewCards) }
                        )
                        FilterChip(
                            selected = prefs.viewMode == CustomerViewMode.COMPACT_LIST,
                            onClick = { onSetViewMode(CustomerViewMode.COMPACT_LIST) },
                            label = { Text(s.viewCompact) }
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = if (s.isPersian) "سیم‌کارت ارسال پیامک" else "SMS SIM Card",
                        style = MaterialTheme.typography.titleSmall
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = prefs.preferredSimSlot == 2,
                            onClick = { onSetPreferredSimSlot(2) },
                            label = { Text(if (s.isPersian) "حفظ سیم قبلی / پیش‌فرض (پیشنهادی)" else "Keep Thread / Default (Recommended)") }
                        )
                        FilterChip(
                            selected = prefs.preferredSimSlot == 0,
                            onClick = { onSetPreferredSimSlot(0) },
                            label = { Text(if (s.isPersian) "سیم‌کارت 1" else "SIM 1") }
                        )
                        FilterChip(
                            selected = prefs.preferredSimSlot == 1,
                            onClick = { onSetPreferredSimSlot(1) },
                            label = { Text(if (s.isPersian) "سیم‌کارت 2" else "SIM 2") }
                        )
                        FilterChip(
                            selected = prefs.preferredSimSlot == -1,
                            onClick = { onSetPreferredSimSlot(-1) },
                            label = { Text(if (s.isPersian) "پرسش در ارسال" else "Ask Before Send") }
                        )
                    }
                    Text(
                        text = if (s.isPersian) {
                            "در برنامه Google Messages، تغییر سیم‌کارت از طریق برنامه دیگر نادیده گرفته می‌شود. با گزینه «حفظ سیم قبلی / پیش‌فرض»، هیچ دستوری برای تغییر سیم ارسال نمی‌شود تا دقیقاً از همان سیم‌کارت چت یا پیش‌فرض گوشی استفاده شود."
                        } else {
                            "Google Messages ignores third-party SIM extras. 'Keep Thread / Default' sends zero slot extras so it keeps the exact SIM already used in that chat or your system default SMS SIM."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(intent) }.onFailure {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.SimCard, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (s.isPersian) "باز کردن تنظیمات سیم‌کارت گوشی" else "Open Phone SIM Settings")
                    }
                }
            }
        }

        item { Text(s.securitySection, style = MaterialTheme.typography.titleMedium) }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleAppLock(!prefs.appLockEnabled) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.appLockTitle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            s.appLockDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = prefs.appLockEnabled,
                        onCheckedChange = onToggleAppLock
                    )
                }
            }
        }

        item { Text(s.dataTools, style = MaterialTheme.typography.titleMedium) }
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column {
                    SettingsActionRow(Icons.Rounded.Upload, s.importExcel, s.importExcelDesc, onImportExcel)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsActionRow(Icons.Rounded.Download, s.exportAllExcel, s.exportAllExcelDesc, onExportExcel)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsActionRow(Icons.Rounded.Backup, s.createBackup, s.createBackupDesc, onCreateBackup)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsActionRow(Icons.Rounded.Restore, s.restoreBackup, s.restoreBackupDesc, onRestoreBackup)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsActionRow(Icons.Rounded.History, s.operationHistory, s.operationHistoryDesc, onOpenHistory)
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(s.aboutCliento, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(2.dp))
                        Text(s.aboutClientoDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
