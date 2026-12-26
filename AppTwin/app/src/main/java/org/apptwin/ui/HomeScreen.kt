package org.apptwin.ui

import android.Manifest
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.apptwin.GroupAppItem
import org.apptwin.GroupItem
import org.apptwin.MainUiState
import org.apptwin.HomeUiState
import org.apptwin.MainSessionUiState
import org.apptwin.spaces.CloneLifecycleState
import org.apptwin.spaces.SpaceLifecycleState

@Composable
fun HomeScreen(
    state: MainUiState,
    onCreateGroup: () -> Unit,
    onLaunch: (GroupAppItem) -> Unit = {},
    onAddApp: (String) -> Unit = {},
    onRenameSpace: (String, String) -> Unit = { _, _ -> },
    onDeleteSpace: (String) -> Unit = {},
    onOpenSpaceDetails: (String) -> Unit = {},
    onClearAllAppData: (String) -> Unit = {},
    onUninstallApp: (GroupAppItem) -> Unit = {},
    onCreateShortcut: (GroupAppItem) -> Unit = {},
    onRepairApp: (GroupAppItem) -> Unit = {},
    clearingStorageAppKey: String? = null,
    onClearStorage: (GroupAppItem) -> Unit = {},
    onSetPermission: (GroupAppItem, String, Boolean) -> Unit = { _, _, _ -> },
) {
    HomeScreen(
        state = HomeUiState(groups = state.groups, isRefreshing = state.isRefreshing, dataWarnings = state.dataWarnings, error = state.homeError, createSpaceError = state.createSpaceError, isCreatingGroup = state.isCreatingGroup),
        session = MainSessionUiState(busyGroupId = state.busyGroupId, clearingStorageGroupId = state.clearingStorageGroupId, archiveBusyGroupId = state.archiveBusyGroupId, uninstallingAppKey = state.uninstallingAppKey, launchingAppKey = state.launchingAppKey, shortcutAppKey = state.shortcutAppKey, repairingAppKey = state.repairingAppKey, isCreatingSpaceFromBackup = state.isCreatingSpaceFromBackup),
        onCreateGroup = onCreateGroup,
        onLaunch = onLaunch,
        onAddApp = onAddApp,
        onRenameSpace = onRenameSpace,
        onDeleteSpace = onDeleteSpace,
        onOpenSpaceDetails = onOpenSpaceDetails,
        onClearAllAppData = onClearAllAppData,
        onUninstallApp = onUninstallApp,
        onCreateShortcut = onCreateShortcut,
        onRepairApp = onRepairApp,
        clearingStorageAppKey = clearingStorageAppKey,
        onClearStorage = onClearStorage,
        onSetPermission = onSetPermission,
    )
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    session: MainSessionUiState = MainSessionUiState(),
    onRefresh: () -> Unit = {},
    onCreateGroup: () -> Unit,
    onLaunch: (GroupAppItem) -> Unit = {},
    onAddApp: (String) -> Unit = {},
    onRenameSpace: (String, String) -> Unit = { _, _ -> },
    onDeleteSpace: (String) -> Unit = {},
    onOpenSpaceDetails: (String) -> Unit = {},
    onClearAllAppData: (String) -> Unit = {},
    onUninstallApp: (GroupAppItem) -> Unit = {},
    onCreateShortcut: (GroupAppItem) -> Unit = {},
    onRepairApp: (GroupAppItem) -> Unit = {},
    clearingStorageAppKey: String? = null,
    onClearStorage: (GroupAppItem) -> Unit = {},
    onSetPermission: (GroupAppItem, String, Boolean) -> Unit = { _, _, _ -> },
) {
    var collapsedGroupIds by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var renameGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var clearAllGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var uninstallTargetKey by rememberSaveable { mutableStateOf<String?>(null) }
    var clearStorageTargetKey by rememberSaveable { mutableStateOf<String?>(null) }
    var permissionTargetKey by rememberSaveable { mutableStateOf<String?>(null) }
    val visibleGroupIds = state.groups.map(GroupItem::groupId).toSet()
    val allExpanded = state.groups.isNotEmpty() &&
        collapsedGroupIds.none { it in visibleGroupIds }

    Column(modifier = Modifier.fillMaxSize()) {
        state.error?.takeIf { state.groups.isNotEmpty() }?.let { error ->
            Row(modifier = Modifier.padding(16.dp).testTag("home-error")) {
                Text(error, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onRefresh, modifier = Modifier.testTag("home-retry")) { Text("Reload") }
            }
        }
        if (state.dataWarnings.isNotEmpty()) {
            DataIntegrityWarning(
                count = state.dataWarnings.size,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp),
            )
        }
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val spaceColumns = if (maxWidth >= 720.dp) 2 else 1
            if (state.groups.isEmpty() && state.isRefreshing) {
                CircularProgressIndicator(modifier = Modifier.testTag("home-loading").padding(24.dp))
            } else if (state.groups.isEmpty() && (state.error != null || state.dataWarnings.isNotEmpty())) {
                Column(modifier = Modifier.padding(24.dp).testTag("home-error")) {
                    Text(state.error ?: "Failed to read space data; please reload.", color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onRefresh, modifier = Modifier.testTag("home-retry")) { Text("Reload") }
                }
            } else if (state.groups.isEmpty()) {
                EmptyGroups(onCreateGroup)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 104.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    item {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            TextButton(
                                modifier = Modifier.testTag("expand-all-spaces"),
                                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
                                onClick = {
                                    collapsedGroupIds = if (allExpanded) {
                                        state.groups.map(GroupItem::groupId)
                                    } else {
                                        emptyList()
                                    }
                                },
                            ) {
                                Icon(
                                    if (allExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                )
                                Text(
                                    if (allExpanded) "Collapse All" else "Expand All",
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                    items(
                        items = state.groups.chunked(spaceColumns),
                        key = { row -> row.joinToString(":", transform = GroupItem::groupId) },
                    ) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            rowItems.forEach { item ->
                                Box(modifier = Modifier.weight(1f)) {
                                    ExpandableSpaceCard(
                                        item = item,
                                        expanded = item.groupId !in collapsedGroupIds,
                                        isBusy = session.isCreatingSpaceFromBackup ||
                                            session.busyGroupId == item.groupId ||

                                            session.clearingStorageGroupId == item.groupId ||
                                            session.archiveBusyGroupId == item.groupId ||
                                            session.uninstallingAppKey
                                                ?.startsWith("${item.groupId}:") == true,
                                        gmsBusyMessage = null,
                                        launchingAppKey = session.launchingAppKey,
                                        uninstallingAppKey = session.uninstallingAppKey,
                                        shortcutAppKey = session.shortcutAppKey,
                                        repairingAppKey = session.repairingAppKey,
                                        onToggleExpanded = {
                                            collapsedGroupIds = if (item.groupId in collapsedGroupIds) {
                                                collapsedGroupIds - item.groupId
                                            } else {
                                                collapsedGroupIds + item.groupId
                                            }
                                        },
                                        onLaunch = onLaunch,
                                        onAddApp = { onAddApp(item.groupId) },
                                        onRename = { renameGroupId = item.groupId },
                                        onDelete = { deleteGroupId = item.groupId },
                                        onOpenDetails = { onOpenSpaceDetails(item.groupId) },
                                        onClearAllAppData = { clearAllGroupId = item.groupId },
                                        onUninstall = { uninstallTargetKey = it.launchKey },
                                        onCreateShortcut = onCreateShortcut,
                                        onRepair = onRepairApp,
                                        onClearStorage = { clearStorageTargetKey = it.launchKey },
                                        onManagePermissions = { onOpenSpaceDetails(it.groupId) },
                                        clearingStorageAppKey = clearingStorageAppKey,
                                    )
                                }
                            }
                            repeat(spaceColumns - rowItems.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }

    val renamedGroup = state.groups.firstOrNull { it.groupId == renameGroupId }
    val deleteGroup = state.groups.firstOrNull { it.groupId == deleteGroupId }
    val clearAllGroup = state.groups.firstOrNull { it.groupId == clearAllGroupId }
    val allApps = state.groups.flatMap(GroupItem::apps)
    val uninstallTarget = allApps.firstOrNull { it.launchKey == uninstallTargetKey }
    val clearStorageTarget = allApps.firstOrNull { it.launchKey == clearStorageTargetKey }
    val permissionTarget = allApps.firstOrNull { it.launchKey == permissionTargetKey }

    renamedGroup?.let { group ->
        RenameGroupDialog(
            group = group,
            onDismiss = { renameGroupId = null },
            onConfirm = { name ->
                onRenameSpace(group.groupId, name)
                renameGroupId = null
            },
        )
    }
    deleteGroup?.let { group ->
        DeleteSpaceDialog(
            group = group,
            onDismiss = { deleteGroupId = null },
            onConfirm = {
                onDeleteSpace(group.groupId)
                deleteGroupId = null
            },
        )
    }
    clearAllGroup?.let { group ->
        val isClearing = session.clearingStorageGroupId == group.groupId
        var clearWasInProgress by rememberSaveable(group.groupId) { mutableStateOf(false) }
        LaunchedEffect(isClearing) {
            if (isClearing) {
                clearWasInProgress = true
            } else if (clearWasInProgress) {
                clearWasInProgress = false
                clearAllGroupId = null
            }
        }
        ClearAllSpaceDataDialog(
            group = group,
            isClearing = isClearing,
            onDismiss = {
                if (session.clearingStorageGroupId != group.groupId) clearAllGroupId = null
            },
            onConfirm = { onClearAllAppData(group.groupId) },
        )
    }
    uninstallTarget?.let { app ->
        UninstallAppDialog(
            app = app,
            onDismiss = { uninstallTargetKey = null },
            onConfirm = {
                onUninstallApp(app)
                uninstallTargetKey = null
            },
        )
    }
    clearStorageTarget?.let { app ->
        ClearAppStorageDialog(
            app = app,
            isClearingStorage = clearingStorageAppKey == app.launchKey,
            onDismiss = { if (clearingStorageAppKey != app.launchKey) clearStorageTargetKey = null },
            onConfirm = { onClearStorage(app) },
        )
    }
    permissionTarget?.let { app ->
        ClonePermissionDialog(
            app = app,
            onDismiss = { permissionTargetKey = null },
            onSetPermission = { permission, granted -> onSetPermission(app, permission, granted) },
        )
    }
}

@Composable
internal fun ExportSpaceArchiveDialog(
    group: GroupItem,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        modifier = Modifier.testTag("export-space-archive-dialog"),
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Archive, contentDescription = null) },
        title = { Text("Back up \"${group.name}\"?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Backup includes apps, login sessions, data, and Google services compat data in this space.")
                Text(
                    "Backups are unencrypted; anyone with the file may access accounts, chats, and tokens. Store only in trusted locations.",
                    color = MaterialTheme.colorScheme.error,
                )
                if (group.contains("jp.naver.line.android")) {
                    Text(
                        "Backups with LINE can only be restored on the same device while AppTwin data exists and the original space is deleted. Creating a new LINE backup invalidates older ones.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(modifier = Modifier.testTag("confirm-export-space"), onClick = onConfirm) {
                Text("Create Backup")
            }
        },
        dismissButton = {
            TextButton(
                modifier = Modifier.testTag("cancel-export-space"),
                onClick = onDismiss,
            ) { Text("Cancel") }
        },
    )
}

@Composable
internal fun DeleteSpaceDialog(
    group: GroupItem,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        modifier = Modifier.testTag("delete-space-dialog"),
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.Delete,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        title = { Text("Delete \"${group.name}\"?") },
        text = {
            Text(
                "Permanently deletes this space, ${group.apps.size} cloned app(s), their logins, app data, and Google services data; " +
                    "Home shortcuts will be disabled. Original apps and other spaces are unaffected. Cannot be undone.",
            )
        },
        confirmButton = {
            Button(
                modifier = Modifier.testTag("confirm-delete-space"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                onClick = onConfirm,
            ) { Text("Delete Permanently") }
        },
        dismissButton = {
            TextButton(
                modifier = Modifier.testTag("cancel-delete-space"),
                onClick = onDismiss,
            ) { Text("Cancel") }
        },
    )
}

@Composable
internal fun ClearAllSpaceDataDialog(
    group: GroupItem,
    isClearing: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        modifier = Modifier.testTag("clear-all-space-data-dialog"),
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Clear all app data in \"${group.name}\"?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Stops and permanently clears login, app data, cache, and private external files for all ${group.apps.size} app(s) in this space.")
                Text(
                    "The apps, this space, shared files, and Google/microG data will be kept. If interrupted, already-cleared apps cannot be restored.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                modifier = Modifier.testTag("confirm-clear-all-space-data"),
                enabled = !isClearing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                onClick = onConfirm,
            ) { Text(if (isClearing) "Clearing…" else "Clear All Data") }
        },
        dismissButton = {
            TextButton(enabled = !isClearing, onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun UninstallAppDialog(app: GroupAppItem, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        modifier = Modifier.testTag("uninstall-app-dialog"),
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Uninstall \"${app.appLabel}\"?") },
        text = {
            Text(
                "Removes only this clone from \"${app.groupName}\" and permanently deletes its login and data. Original app and other spaces are unaffected. Cannot be undone.",
            )
        },
        confirmButton = { Button(modifier = Modifier.testTag("confirm-uninstall-app"), onClick = onConfirm) { Text("Uninstall") } },
        dismissButton = { TextButton(modifier = Modifier.testTag("cancel-uninstall-app"), onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ClearAppStorageDialog(
    app: GroupAppItem,
    isClearingStorage: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        modifier = Modifier.testTag("clear-storage-dialog"),
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Clear storage for \"${app.appLabel}\"?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Stops this clone and permanently deletes its login, app data, cache, and private external files.")
                Text(
                    "Files shared with other clones in this space are kept. Original app and other spaces are unaffected. Cannot be undone.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                modifier = Modifier.testTag("confirm-clear-storage"),
                enabled = !isClearingStorage,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                onClick = onConfirm,
            ) { Text(if (isClearingStorage) "Clearing…" else "Clear Storage") }
        },
        dismissButton = {
            TextButton(
                modifier = Modifier.testTag("cancel-clear-storage"),
                enabled = !isClearingStorage,
                onClick = onDismiss,
            ) { Text("Cancel") }
        },
    )
}

@Composable
private fun ClonePermissionDialog(
    app: GroupAppItem,
    onDismiss: () -> Unit,
    onSetPermission: (String, Boolean) -> Unit,
) {
    AlertDialog(
        modifier = Modifier.testTag("clone-permission-dialog"),
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Security, contentDescription = null) },
        title = { Text("Space permissions for ${app.appLabel}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    "Permission decisions apply only to \"${app.groupName}\". Original apps and other spaces are unaffected; actual camera/mic support may vary by app and device.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PermissionToggle(
                    label = "Camera",
                    checked = app.cameraGranted,
                    onCheckedChange = { onSetPermission(Manifest.permission.CAMERA, it) },
                )
                PermissionToggle(
                    label = "Microphone",
                    checked = app.microphoneGranted,
                    onCheckedChange = {
                        onSetPermission(Manifest.permission.RECORD_AUDIO, it)
                    },
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun PermissionToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontWeight = FontWeight.Medium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun DataIntegrityWarning(count: Int, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("data-integrity-warning"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Error, contentDescription = null)
            Column {
                Text("Detected $count space data issue(s)", fontWeight = FontWeight.Bold)
                Text("Unreadable original data preserved. Repair first to avoid overwriting recoverable data.")
            }
        }
    }
}

@Composable
private fun ExpandableSpaceCard(
    item: GroupItem,
    expanded: Boolean,
    isBusy: Boolean,
    gmsBusyMessage: String?,
    launchingAppKey: String?,
    uninstallingAppKey: String?,
    shortcutAppKey: String?,
    repairingAppKey: String?,
    onToggleExpanded: () -> Unit,
    onLaunch: (GroupAppItem) -> Unit,
    onAddApp: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onOpenDetails: () -> Unit,
    onClearAllAppData: () -> Unit,
    onUninstall: (GroupAppItem) -> Unit,
    onCreateShortcut: (GroupAppItem) -> Unit,
    onRepair: (GroupAppItem) -> Unit,
    onClearStorage: (GroupAppItem) -> Unit,
    onManagePermissions: (GroupAppItem) -> Unit,
    clearingStorageAppKey: String?,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SpaceLifecycleAvatar(
                    item = item,
                    enabled = !isBusy,
                    onOpenDetails = onOpenDetails,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        item.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        when (item.lifecycle) {
                            SpaceLifecycleState.READY -> "${item.apps.size} app(s)"
                            SpaceLifecycleState.DELETING -> "Deleting"
                            else -> "${item.apps.size} app(s) · ${spaceLifecycleLabel(item.lifecycle)}"
                        },
                        modifier = Modifier.padding(top = 3.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box {
                    IconButton(
                        modifier = Modifier.testTag("space-manage-${item.groupId}"),
                        enabled = !isBusy,
                        onClick = onOpenDetails,
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = "Manage ${item.name}")
                    }

                }
                if (isBusy && gmsBusyMessage == null) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    IconButton(
                        modifier = Modifier.testTag("space-expand-${item.groupId}"),
                        onClick = onToggleExpanded,
                    ) {
                        Icon(
                            if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (expanded) {
                                "Collapse ${item.name}"
                            } else {
                                "Expand ${item.name}"
                            },
                        )
                    }
                }
            }
            gmsBusyMessage?.let { message ->
                Row(
                    modifier = Modifier
                        .padding(top = 14.dp)
                        .testTag("gms-busy-space-${item.groupId}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (expanded) {
                if (item.apps.isEmpty()) {
                    Button(
                        modifier = Modifier
                            .padding(top = 16.dp)
                            .testTag("home-add-app-${item.groupId}"),
                        onClick = onAddApp,
                        enabled = item.lifecycle == SpaceLifecycleState.READY && !isBusy,
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text("Add App", modifier = Modifier.padding(start = 8.dp))
                    }
                } else {
                    HomeAppGrid(
                        modifier = Modifier.padding(top = 16.dp),
                        groupId = item.groupId,
                        apps = item.apps,
                        launchingAppKey = launchingAppKey,
                        uninstallingAppKey = uninstallingAppKey,
                        shortcutAppKey = shortcutAppKey,
                        repairingAppKey = repairingAppKey,
                        clearingStorageAppKey = clearingStorageAppKey,
                        enabled = item.lifecycle == SpaceLifecycleState.READY && !isBusy,
                        onLaunch = onLaunch,
                        onUninstall = onUninstall,
                        onCreateShortcut = onCreateShortcut,
                        onRepair = onRepair,
                        onClearStorage = onClearStorage,
                        onManagePermissions = onManagePermissions,
                        onAddApp = onAddApp,
                    )
                }
            }
        }
    }
}


@Composable
private fun HomeAppGrid(
    modifier: Modifier,
    groupId: String,
    apps: List<GroupAppItem>,
    launchingAppKey: String?,
    uninstallingAppKey: String?,
    shortcutAppKey: String?,
    repairingAppKey: String?,
    clearingStorageAppKey: String?,
    enabled: Boolean,
    onLaunch: (GroupAppItem) -> Unit,
    onUninstall: (GroupAppItem) -> Unit,
    onCreateShortcut: (GroupAppItem) -> Unit,
    onRepair: (GroupAppItem) -> Unit,
    onClearStorage: (GroupAppItem) -> Unit,
    onManagePermissions: (GroupAppItem) -> Unit,
    onAddApp: () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns = when {
            maxWidth >= 760.dp -> 6
            maxWidth >= 560.dp -> 4
            else -> 3
        }
        val cells = buildList<GroupAppItem?> {
            addAll(apps)
            add(null)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            cells.chunked(columns).forEach { rowCells ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowCells.forEach { app ->
                        if (app == null) {
                            AddAppTile(
                                enabled = enabled,
                                onClick = onAddApp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home-add-app-$groupId"),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home-app-tile-${app.launchKey}"),
                            ) {
                                AppGridTile(
                                    app = app,
                                    isLaunching = launchingAppKey == app.launchKey,
                                    isUninstalling = uninstallingAppKey == app.launchKey,
                                    isCreatingShortcut = shortcutAppKey == app.launchKey,
                                    isRepairing = repairingAppKey == app.launchKey,
                                    isClearingStorage = clearingStorageAppKey == app.launchKey,
                                    enabled = enabled && launchingAppKey == null,
                                    onClick = { onLaunch(app) },
                                    onUninstall = { onUninstall(app) },
                                    onCreateShortcut = { onCreateShortcut(app) },
                                    onRepair = { onRepair(app) },
                                    onClearStorage = { onClearStorage(app) },
                                    onManagePermissions = { onManagePermissions(app) },
                                )
                            }
                        }
                    }
                    repeat(columns - rowCells.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private fun spaceLifecycleLabel(lifecycle: SpaceLifecycleState): String = when (lifecycle) {
    SpaceLifecycleState.READY -> "Ready"
    SpaceLifecycleState.CREATING -> "Creating"
    SpaceLifecycleState.REPAIRING -> "Repairing"
    SpaceLifecycleState.NEEDS_REPAIR -> "Needs Repair"
    SpaceLifecycleState.DELETING -> "Deleting"
}

@Composable
private fun SpaceLifecycleAvatar(
    item: GroupItem,
    enabled: Boolean,
    onOpenDetails: () -> Unit,
) {
    val lifecycle = item.lifecycle
    val processing = lifecycle == SpaceLifecycleState.CREATING ||
        lifecycle == SpaceLifecycleState.REPAIRING ||
        lifecycle == SpaceLifecycleState.DELETING
    val ringColor = when (lifecycle) {
        SpaceLifecycleState.READY -> Color(0xFF66D7C0)
        SpaceLifecycleState.CREATING, SpaceLifecycleState.REPAIRING -> Color(0xFFF4C36A)
        SpaceLifecycleState.NEEDS_REPAIR -> Color(0xFFFF8A80)
        SpaceLifecycleState.DELETING -> Color(0xFFB2BAC4)
    }
    val badgeIcon = when (lifecycle) {
        SpaceLifecycleState.READY -> Icons.Default.CheckCircle
        SpaceLifecycleState.CREATING -> Icons.Default.Add
        SpaceLifecycleState.REPAIRING -> Icons.Default.Build
        SpaceLifecycleState.NEEDS_REPAIR -> Icons.Default.Error
        SpaceLifecycleState.DELETING -> Icons.Default.Remove
    }
    // Compose animation honors the platform animator duration scale, including zero.
    val rotation = if (processing) {
        val transition = rememberInfiniteTransition(label = "space-lifecycle")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "space-lifecycle-ring",
        )
        angle
    } else {
        0f
    }
    Box(
        modifier = Modifier
            .size(50.dp)
            .testTag("space-status-${item.groupId}")
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = "Open Details",
                onClick = onOpenDetails,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "${item.name}, open details"
                stateDescription = spaceLifecycleLabel(lifecycle)
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color(0xFF25343D))
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Text(
                item.name.trim().take(1).ifEmpty { "Empty" },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFE2EDF3),
            )
        }
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
            val strokeWidth = 3.dp.toPx()
            val inset = strokeWidth / 2
            val ringSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            if (processing) {
                repeat(3) { segment ->
                    drawArc(
                        color = ringColor,
                        startAngle = rotation - 90f + segment * 120f,
                        sweepAngle = 84f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = ringSize,
                        style = Stroke(strokeWidth, cap = StrokeCap.Round),
                    )
                }
            } else {
                drawCircle(color = ringColor, radius = size.minDimension / 2 - inset, style = Stroke(strokeWidth))
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(19.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Icon(badgeIcon, contentDescription = null, tint = ringColor, modifier = Modifier.size(13.dp))
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun AppGridTile(
    app: GroupAppItem,
    isLaunching: Boolean,
    isUninstalling: Boolean,
    isCreatingShortcut: Boolean,
    isRepairing: Boolean,
    isClearingStorage: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onUninstall: () -> Unit,
    onCreateShortcut: () -> Unit,
    onRepair: () -> Unit,
    onClearStorage: () -> Unit,
    onManagePermissions: () -> Unit,
) {
    var menuExpanded by remember(app.launchKey) { mutableStateOf(false) }
    val busy = isLaunching || isUninstalling || isCreatingShortcut || isRepairing || isClearingStorage
    val launchEnabled = enabled && app.canAttemptLaunch && !busy
    val menuEnabled = enabled && !busy
    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.82f)
                .clip(MaterialTheme.shapes.medium)
                .semantics {
                    stateDescription = when {
                        isUninstalling -> "Uninstalling"
                        isLaunching -> "Opening"
                        isCreatingShortcut -> "Creating shortcut"
                        isRepairing -> "Resyncing"
                        isClearingStorage -> "Clearing storage"
                        !app.canAttemptLaunch -> "Original app removed"
                        !enabled -> "Temporarily unavailable"
                        else -> "Ready"
                    }
                }
                .testTag("group-app-tile-${app.launchKey}")
                .combinedClickable(
                    enabled = menuEnabled,
                    role = Role.Button,
                    onClickLabel = "Open ${app.appLabel}",
                    onLongClickLabel = "Open App Menu",
                    onLongClick = { menuExpanded = true },
                    onClick = { if (launchEnabled) onClick() },
                )
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(contentAlignment = Alignment.Center) {
                AppIcon(packageName = app.app.packageName, size = 52.dp)
                if (busy) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.52f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
            Text(
                app.appLabel,
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                when {
                    isUninstalling -> "Removing…"
                    isCreatingShortcut -> "Creating shortcut…"
                    isRepairing -> "Resyncing…"
                    isClearingStorage -> "Clearing storage…"
                    !app.canAttemptLaunch -> "Original app removed"
                    isLaunching -> "Opening…"
                    app.lifecycle == CloneLifecycleState.READY -> app.launchStatus
                    else -> cloneLifecycleLabel(app.lifecycle)
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (!app.canAttemptLaunch) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(
            modifier = Modifier.testTag("group-app-menu-${app.launchKey}"),
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            DropdownMenuItem(
                modifier = Modifier.testTag("permissions-app-${app.launchKey}"),
                text = { Text("Space Permissions") },
                leadingIcon = { Icon(Icons.Default.Security, contentDescription = null) },
                enabled = menuEnabled && app.sourceInstalled,
                onClick = {
                    menuExpanded = false
                    onManagePermissions()
                },
            )
            DropdownMenuItem(
                modifier = Modifier.testTag("repair-app-${app.launchKey}"),
                text = { Text("Resync App") },
                leadingIcon = { Icon(Icons.Default.Build, contentDescription = null) },
                enabled = menuEnabled,
                onClick = {
                    menuExpanded = false
                    onRepair()
                },
            )
            DropdownMenuItem(
                modifier = Modifier.testTag("shortcut-app-${app.launchKey}"),
                text = { Text("Create Home Shortcut") },
                leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
                enabled = menuEnabled && app.sourceInstalled,
                onClick = {
                    menuExpanded = false
                    onCreateShortcut()
                },
            )
            DropdownMenuItem(
                modifier = Modifier.testTag("clear-storage-app-${app.launchKey}"),
                text = {
                    Text(
                        "Clear Storage",
                        color = MaterialTheme.colorScheme.error,
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                enabled = menuEnabled,
                onClick = {
                    menuExpanded = false
                    onClearStorage()
                },
            )
            DropdownMenuItem(
                modifier = Modifier.testTag("uninstall-app-${app.launchKey}"),
                text = {
                    Text(
                        "Uninstall",
                        color = MaterialTheme.colorScheme.error,
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                enabled = menuEnabled,
                onClick = {
                    menuExpanded = false
                    onUninstall()
                },
            )
        }
    }
}

private fun cloneLifecycleLabel(lifecycle: CloneLifecycleState): String = when (lifecycle) {
    CloneLifecycleState.PREPARING -> "Preparing"
    CloneLifecycleState.READY -> "Available"
    CloneLifecycleState.LAUNCHING -> "Opening"
    CloneLifecycleState.UPDATING -> "Updating"
    CloneLifecycleState.SOURCE_MISSING -> "Original app removed"
    CloneLifecycleState.UNSUPPORTED -> "Not supported yet"
    CloneLifecycleState.NEEDS_REPAIR -> "Needs Repair"
    CloneLifecycleState.REPAIRING -> "Repairing"
    CloneLifecycleState.REMOVING -> "Removing"
}

@Composable
private fun AddAppTile(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.82f)
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Text(
            "Add App",
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun EmptyGroups(onCreateGroup: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(42.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Text(
            "Create Your First Space",
            modifier = Modifier.padding(top = 24.dp),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "Each space has isolated logins and app data; original apps remain untouched.",
            modifier = Modifier.padding(top = 10.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        OutlinedButton(
            modifier = Modifier.padding(top = 24.dp),
            onClick = onCreateGroup,
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text("Create Space", modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
internal fun RenameGroupDialog(
    group: GroupItem,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by rememberSaveable(group.groupId) { mutableStateOf(group.name) }
    val trimmedName = name.trim()
    val nameError = when {
        name.isNotEmpty() && trimmedName.isEmpty() -> "Name cannot be blank"
        trimmedName.length > 40 -> "Name can be up to 40 characters"
        else -> null
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Space") },
        text = {
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Space Name") },
                isError = nameError != null,
                supportingText = nameError?.let { message -> { Text(message) } },
            )
        },
        confirmButton = {
            TextButton(
                enabled = trimmedName.isNotEmpty() && trimmedName.length <= 40,
                onClick = { onConfirm(trimmedName) },
            ) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private data class StatusVisual(val label: String, val icon: ImageVector)
