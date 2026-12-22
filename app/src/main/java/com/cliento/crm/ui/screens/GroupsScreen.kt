package com.cliento.crm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.cliento.crm.core.util.DigitUtils
import com.cliento.crm.data.local.DashboardStats
import com.cliento.crm.data.local.GroupEntity
import com.cliento.crm.data.local.GroupWithCount
import com.cliento.crm.data.local.TagEntity
import com.cliento.crm.data.local.TagWithCount
import com.cliento.crm.ui.i18n.LocalStrings
import com.cliento.crm.ui.theme.AccentPalette
import com.cliento.crm.ui.theme.parseColorHex

@Composable
fun GroupsScreen(
    stats: DashboardStats,
    groups: List<GroupWithCount>,
    tags: List<TagWithCount>,
    onOpenPurchased: () -> Unit,
    onOpenNotPurchased: () -> Unit,
    onOpenNoMessages: () -> Unit,
    onOpenRecentActive: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenGroup: (Long) -> Unit,
    onOpenTag: (Long) -> Unit,
    onSaveGroup: (id: Long?, name: String, description: String, colorHex: String, onResult: (Result<Long>) -> Unit) -> Unit,
    onDeleteGroup: (GroupEntity) -> Unit,
    onSaveTag: (id: Long?, name: String, colorHex: String, onResult: (Result<Long>) -> Unit) -> Unit,
    onDeleteTag: (TagEntity) -> Unit
) {
    val s = LocalStrings.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Groups, 1=Tags
    var editingGroup by remember { mutableStateOf<GroupEntity?>(null) }
    var showGroupDialog by remember { mutableStateOf(false) }
    var deletingGroup by remember { mutableStateOf<GroupEntity?>(null) }

    var editingTag by remember { mutableStateOf<TagEntity?>(null) }
    var showTagDialog by remember { mutableStateOf(false) }
    var deletingTag by remember { mutableStateOf<TagEntity?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) {
                        editingGroup = null
                        showGroupDialog = true
                    } else {
                        editingTag = null
                        showTagDialog = true
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = if (selectedTab == 0) s.newGroup else s.newTag)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(s.navGroups) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(s.tagsTab) })
            }

            if (selectedTab == 0) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item { Text(s.autoGroups, style = MaterialTheme.typography.titleMedium) }
                    item {
                        AutoGroupCard(s.purchased, stats.purchasedCount, Icons.Rounded.CheckCircle, MaterialTheme.colorScheme.secondary, onOpenPurchased)
                    }
                    item {
                        AutoGroupCard(s.notPurchased, stats.notPurchasedCount, Icons.Rounded.Schedule, MaterialTheme.colorScheme.tertiary, onOpenNotPurchased)
                    }
                    item {
                        AutoGroupCard(s.onlyNoMessages, stats.noMessageCount, Icons.Rounded.MarkEmailUnread, MaterialTheme.colorScheme.primary, onOpenNoMessages)
                    }
                    item {
                        AutoGroupCard(s.recentActive30d, stats.recentActiveCount, Icons.Rounded.Update, Color(0xFF0F766E), onOpenRecentActive)
                    }
                    item {
                        AutoGroupCard(s.archivedDeleted, stats.deletedCount, Icons.Rounded.DeleteOutline, MaterialTheme.colorScheme.error, onOpenTrash)
                    }

                    item {
                        Spacer(Modifier.height(8.dp))
                        Text(s.customGroups, style = MaterialTheme.typography.titleMedium)
                    }
                    if (groups.isEmpty()) {
                        item {
                            Text(s.noGroupsYet, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(groups, key = { "group_${it.group.id}" }) { item ->
                            val color = parseColorHex(item.group.colorHex)
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenGroup(item.group.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(14.dp).clip(CircleShape).background(color))
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.group.name, style = MaterialTheme.typography.titleSmall)
                                        if (item.group.description.isNotBlank()) {
                                            Text(item.group.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.14f)) {
                                        Text(
                                            text = DigitUtils.localizeDigits(s.customersCount(item.customerCount), s.isPersian),
                                            color = color,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    IconButton(onClick = { editingGroup = item.group; showGroupDialog = true }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = s.edit, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { deletingGroup = item.group }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (tags.isEmpty()) {
                        item {
                            Text(s.empty, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        items(tags, key = { "tag_${it.tag.id}" }) { item ->
                            val color = parseColorHex(item.tag.colorHex)
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenTag(item.tag.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(14.dp).clip(CircleShape).background(color))
                                    Spacer(Modifier.width(12.dp))
                                    Text(item.tag.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.14f)) {
                                        Text(
                                            text = DigitUtils.localizeDigits(s.customersCount(item.customerCount), s.isPersian),
                                            color = color,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    IconButton(onClick = { editingTag = item.tag; showTagDialog = true }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = s.edit, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { deletingTag = item.tag }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }

    if (showGroupDialog) {
        GroupEditorDialog(
            initial = editingGroup,
            onDismiss = { showGroupDialog = false },
            onSave = { name, desc, color, onError ->
                onSaveGroup(editingGroup?.id, name, desc, color) { res ->
                    res.onSuccess { showGroupDialog = false }
                        .onFailure { onError(s.duplicateNameError) }
                }
            }
        )
    }

    if (showTagDialog) {
        TagEditorDialog(
            initial = editingTag,
            onDismiss = { showTagDialog = false },
            onSave = { name, color, onError ->
                onSaveTag(editingTag?.id, name, color) { res ->
                    res.onSuccess { showTagDialog = false }
                        .onFailure { onError(s.duplicateNameError) }
                }
            }
        )
    }

    deletingGroup?.let { g ->
        AlertDialog(
            onDismissRequest = { deletingGroup = null },
            title = { Text(s.confirmDeleteTitle) },
            text = { Text(g.name) },
            confirmButton = {
                Button(
                    onClick = { onDeleteGroup(g); deletingGroup = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(s.delete) }
            },
            dismissButton = { TextButton(onClick = { deletingGroup = null }) { Text(s.cancel) } }
        )
    }

    deletingTag?.let { t ->
        AlertDialog(
            onDismissRequest = { deletingTag = null },
            title = { Text(s.confirmDeleteTitle) },
            text = { Text(t.name) },
            confirmButton = {
                Button(
                    onClick = { onDeleteTag(t); deletingTag = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(s.delete) }
            },
            dismissButton = { TextButton(onClick = { deletingTag = null }) { Text(s.cancel) } }
        )
    }
}

@Composable
private fun AutoGroupCard(
    title: String,
    count: Int,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val s = LocalStrings.current
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Surface(shape = RoundedCornerShape(8.dp), color = tint.copy(alpha = 0.14f)) {
                Text(
                    text = DigitUtils.localizeDigits(s.customersCount(count), s.isPersian),
                    color = tint,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun GroupEditorDialog(
    initial: GroupEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, (String) -> Unit) -> Unit
) {
    val s = LocalStrings.current
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var desc by remember { mutableStateOf(initial?.description.orEmpty()) }
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: AccentPalette.first()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) s.newGroup else s.editGroup) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text(s.groupName) },
                    isError = error != null,
                    supportingText = error?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text(s.description) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(s.color, style = MaterialTheme.typography.labelLarge)
                ColorPickerRow(selectedHex = colorHex, onSelect = { colorHex = it })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        error = s.groupName
                    } else {
                        onSave(name, desc, colorHex) { err -> error = err }
                    }
                }
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}

@Composable
private fun TagEditorDialog(
    initial: TagEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, (String) -> Unit) -> Unit
) {
    val s = LocalStrings.current
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: AccentPalette[1]) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) s.newTag else s.editTag) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text(s.tagName) },
                    isError = error != null,
                    supportingText = error?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(s.color, style = MaterialTheme.typography.labelLarge)
                ColorPickerRow(selectedHex = colorHex, onSelect = { colorHex = it })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        error = s.tagName
                    } else {
                        onSave(name, colorHex) { err -> error = err }
                    }
                }
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}

@Composable
private fun ColorPickerRow(selectedHex: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AccentPalette.forEach { hex ->
            val color = parseColorHex(hex)
            val selected = hex.equals(selectedHex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(color)
                    .then(
                        if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                        else Modifier
                    )
                    .clickable { onSelect(hex) }
            )
        }
    }
}
