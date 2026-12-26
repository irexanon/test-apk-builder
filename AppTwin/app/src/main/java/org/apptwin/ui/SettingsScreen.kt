package org.apptwin.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import android.os.Build
import org.apptwin.runtime.BackgroundServiceState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.apptwin.MainUiState
import org.apptwin.SettingsUiState
import org.apptwin.MainSessionUiState
import org.apptwin.archive.SpaceArchiveCompression
import org.apptwin.permissions.ClonePermissionAction
import org.apptwin.permissions.ClonePermissionCategory
import org.apptwin.permissions.ClonePermissionSummary
import org.apptwin.permissions.ClonePermissionVirtualScope

@Composable
fun SettingsScreen(
    state: MainUiState,
    onArchiveCompressionChange: (SpaceArchiveCompression) -> Unit = {},
    onOpenStorageSettings: () -> Unit,
    onExportDiagnostics: () -> Unit,
    onCreateSpaceFromBackup: () -> Unit = {},
    globalBackupLocation: String? = null,
    onChooseGlobalBackupLocation: () -> Unit = {},
    notificationsGranted: Boolean,
    onRequestNotifications: () -> Unit,
    onPermissionAction: (ClonePermissionSummary) -> Unit,
    backgroundServiceState: BackgroundServiceState = BackgroundServiceState(),
    onBackgroundServiceChange: (Boolean) -> Unit = {},
    onBackgroundServiceRetry: () -> Unit = {},
    onAddBackgroundServiceTile: () -> Unit = {},
) {
    SettingsScreen(
        state = SettingsUiState(archiveCompression = state.archiveCompression, globalBackupLocation = state.globalBackupLocation, allFilesGranted = state.allFilesGranted, downloadCount = state.downloadCount, photoCount = state.photoCount, clonePermissions = state.clonePermissions, diagnosticsReport = state.diagnosticsReport, diagnosticsReportId = state.diagnosticsReportId),
        session = MainSessionUiState(isCreatingSpaceFromBackup = state.isCreatingSpaceFromBackup, archiveBusyGroupId = state.archiveBusyGroupId),
        onArchiveCompressionChange = onArchiveCompressionChange,
        onOpenStorageSettings = onOpenStorageSettings,
        onExportDiagnostics = onExportDiagnostics,
        onCreateSpaceFromBackup = onCreateSpaceFromBackup,
        globalBackupLocation = globalBackupLocation,
        onChooseGlobalBackupLocation = onChooseGlobalBackupLocation,
        notificationsGranted = notificationsGranted,
        onRequestNotifications = onRequestNotifications,
        onPermissionAction = onPermissionAction,
        backgroundServiceState = backgroundServiceState,
        onBackgroundServiceChange = onBackgroundServiceChange,
        onBackgroundServiceRetry = onBackgroundServiceRetry,
        onAddBackgroundServiceTile = onAddBackgroundServiceTile,
    )
}

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    session: MainSessionUiState = MainSessionUiState(),
    onArchiveCompressionChange: (SpaceArchiveCompression) -> Unit = {},
    onOpenStorageSettings: () -> Unit,
    onExportDiagnostics: () -> Unit,
    onCreateSpaceFromBackup: () -> Unit = {},
    globalBackupLocation: String? = null,
    onChooseGlobalBackupLocation: () -> Unit = {},
    notificationsGranted: Boolean,
    onRequestNotifications: () -> Unit,
    onPermissionAction: (ClonePermissionSummary) -> Unit,
    backgroundServiceState: BackgroundServiceState = BackgroundServiceState(),
    onBackgroundServiceChange: (Boolean) -> Unit = {},
    onBackgroundServiceRetry: () -> Unit = {},
    onAddBackgroundServiceTile: () -> Unit = {},
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("settings-list"),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            BackgroundServiceSettingsCard(
                state = backgroundServiceState,
                onEnabledChange = onBackgroundServiceChange,
                onRetry = onBackgroundServiceRetry,
                onAddTile = onAddBackgroundServiceTile,
            )
        }
        item {
            ArchiveExportSettingsCard(
                archiveCompression = state.archiveCompression,
                onArchiveCompressionChange = onArchiveCompressionChange,
                globalBackupLocation = globalBackupLocation,
                onChooseGlobalBackupLocation = onChooseGlobalBackupLocation,
            )
        }
        item {
            SettingsCard(
                icon = { Icon(Icons.Default.Unarchive, contentDescription = null) },
                title = "Restore from Backup",
            ) {
                Text(
                    "Creates a new space without overwriting existing ones. Format, size, and SHA-256 are verified first.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Backups are unencrypted; only use trusted files. Backups containing LINE have device and identity restrictions verified on restore.",
                    modifier = Modifier.padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.error,
                )
                FilledTonalButton(
                    modifier = Modifier
                        .padding(top = 16.dp)
                        .testTag("create-space-from-backup"),
                    enabled = !session.isCreatingSpaceFromBackup && session.archiveBusyGroupId == null,
                    onClick = onCreateSpaceFromBackup,
                ) {
                    Icon(Icons.Default.Unarchive, contentDescription = null)
                    Text(
                        if (session.isCreatingSpaceFromBackup) "Restoring from backup…" else "Select Backup",
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
        item {
            ClonePermissionSettingsCard(
                permissions = state.clonePermissions,
                onPermissionAction = onPermissionAction,
            )
        }
        item {
            SettingsCard(
                icon = {
                    Icon(
                        if (notificationsGranted) Icons.Default.CheckCircle else Icons.Default.Info,
                        contentDescription = null,
                    )
                },
                title = "Clone Notifications",
            ) {
                Text(
                    if (notificationsGranted) {
                        "Notifications enabled; forwarded alerts show the source space."
                    } else {
                        "Notifications not granted. Required on Android 13+ to show clone notifications."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!notificationsGranted) {
                    FilledTonalButton(
                        modifier = Modifier.padding(top = 16.dp),
                        onClick = onRequestNotifications,
                    ) {
                        Text("Allow Notifications")
                    }
                }
            }
        }
        item {
            SettingsCard(
                icon = {
                    Icon(
                        if (state.allFilesGranted) Icons.Default.CheckCircle else Icons.Default.Folder,
                        contentDescription = null,
                    )
                },
                title = "Shared File Access",
            ) {
                Text(
                    if (state.allFilesGranted) {
                        "Enabled · Downloads ${state.downloadCount} · Photos ${state.photoCount}"
                    } else {
                        "Disabled. Enable in system settings only when sharing photos or Downloads."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalButton(
                    modifier = Modifier.padding(top = 16.dp),
                    onClick = onOpenStorageSettings,
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                    Text(
                        if (state.allFilesGranted) "View System Settings" else "Open Permission Settings",
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
        item {
            SettingsCard(
                icon = { Icon(Icons.Default.Share, contentDescription = null) },
                title = "Diagnostics & Support",
            ) {
                Text(
                    "Report includes only version, status, and error codes; space and package names are anonymized. No accounts, notifications, intents, or file contents included.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalButton(
                    modifier = Modifier.padding(top = 16.dp),
                    onClick = onExportDiagnostics,
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Text("Generate & Share Report", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
internal fun BackgroundServiceSettingsCard(
    state: BackgroundServiceState,
    onEnabledChange: (Boolean) -> Unit,
    onRetry: () -> Unit = {},
    onAddTile: () -> Unit,
) {
    SettingsCard(
        modifier = Modifier.testTag("background-service-card"),
        icon = { Icon(Icons.Default.Security, contentDescription = null) },
        title = "AppTwin Background Service",
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    state.busy -> "Switching…"
                    !state.loaded -> "Loading settings…"
                    state.enabled -> "Enabled"
                    else -> "Disabled"
                },
                modifier = Modifier.weight(1f),
            )
            Switch(
                modifier = Modifier
                    .testTag("background-service-switch")
                    .semantics { contentDescription = "AppTwin Background Service" },
                checked = state.enabled,
                enabled = state.loaded && !state.busy,
                onCheckedChange = onEnabledChange,
            )
        }
        Text(
            if (state.enabled) {
                "Allow clones to run in background and receive notifications. Delivery depends on network and app settings."
            } else {
                "Clones only run in the foreground and stop when closed; no background notifications."
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Stays off across app restarts and reboots. Re-enabling may deliver queued messages.",
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
            TextButton(onClick = onRetry, enabled = !state.busy) {
                Text("Retry")
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            TextButton(onClick = onAddTile, modifier = Modifier.testTag("add-background-service-tile")) {
                Text("Add Quick Settings Tile")
            }
        } else {
            Text(
                "You can add the AppTwin Background Service tile from your Quick Settings panel.",
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun ArchiveExportSettingsCard(
    archiveCompression: SpaceArchiveCompression,
    onArchiveCompressionChange: (SpaceArchiveCompression) -> Unit,
    globalBackupLocation: String?,
    onChooseGlobalBackupLocation: () -> Unit,
) {
    SettingsCard(
        modifier = Modifier.testTag("archive-export-settings-card"),
        icon = { Icon(Icons.Default.Folder, contentDescription = null) },
        title = "Backup Settings (Global)",
    ) {
        Text("Shared backup location for all spaces", fontWeight = FontWeight.SemiBold)
        Text(
            backupLocationLabel(globalBackupLocation) ?: "Not set; choose a backup folder",
            modifier = Modifier.padding(top = 8.dp).testTag("global-backup-location"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            modifier = Modifier.testTag("choose-global-backup-location"),
            onClick = onChooseGlobalBackupLocation,
        ) { Text("Select Backup Folder") }
        Text(
            "New backups use the new folder; existing backups stay where they are.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(bottom = 16.dp),
        )
        Text(
            "Compression Level",
            fontWeight = FontWeight.SemiBold,
        )
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
        ) {
            SpaceArchiveCompression.entries.forEachIndexed { index, compression ->
                SegmentedButton(
                    selected = archiveCompression == compression,
                    onClick = { onArchiveCompressionChange(compression) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = SpaceArchiveCompression.entries.size,
                    ),
                    modifier = Modifier
                        .testTag("archive-compression-${compression.name.lowercase()}"),
                ) {
                    Text(archiveCompressionTitle(compression))
                }
            }
        }
        Text(
            archiveCompressionDescription(archiveCompression),
            modifier = Modifier.padding(top = 12.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

private fun archiveCompressionTitle(compression: SpaceArchiveCompression): String = when (compression) {
    SpaceArchiveCompression.HIGH -> "High"
    SpaceArchiveCompression.MEDIUM -> "Medium"
    SpaceArchiveCompression.LOW -> "Low"
}

private fun archiveCompressionDescription(compression: SpaceArchiveCompression): String = when (compression) {
    SpaceArchiveCompression.HIGH -> "Smaller file, slower export"
    SpaceArchiveCompression.MEDIUM -> "Balanced size and export speed"
    SpaceArchiveCompression.LOW -> "Faster export, larger file"
}

@Composable
private fun ClonePermissionSettingsCard(
    permissions: List<ClonePermissionSummary>,
    onPermissionAction: (ClonePermissionSummary) -> Unit,
) {
    val actionable = permissions.filter {
        it.category == ClonePermissionCategory.RUNTIME ||
            it.category == ClonePermissionCategory.SPECIAL
    }
    val automatic = permissions.filter { it.category == ClonePermissionCategory.AUTOMATIC }
    val unsupported = permissions.filter { it.category == ClonePermissionCategory.UNSUPPORTED }
    SettingsCard(
        modifier = Modifier.testTag("clone-permission-card"),
        icon = { Icon(Icons.Default.Security, contentDescription = null) },
        title = "Clone App Permissions",
    ) {
        if (permissions.isEmpty()) {
            Text(
                "No cloned apps added yet; declared permissions will appear here.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SettingsCard
        }
        val readyCount = actionable.count(ClonePermissionSummary::granted)
        Text(
            if (actionable.isEmpty()) {
                "No additional permissions needed right now."
            } else {
                "$readyCount / ${actionable.size} ready"
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        actionable.forEachIndexed { index, permission ->
            if (index == 0) Spacer(Modifier.height(8.dp))
            PermissionRow(permission, onPermissionAction)
        }
        PermissionGroup(
            title = "Auto-granted by system",
            permissions = automatic,
            testTag = "permission-auto-section",
            onPermissionAction = onPermissionAction,
        )
        PermissionGroup(
            title = "Cannot grant or unsupported",
            permissions = unsupported,
            testTag = "permission-unsupported-section",
            onPermissionAction = onPermissionAction,
        )
    }
}

@Composable
private fun PermissionGroup(
    title: String,
    permissions: List<ClonePermissionSummary>,
    testTag: String,
    onPermissionAction: (ClonePermissionSummary) -> Unit,
) {
    if (permissions.isEmpty()) return
    var expanded by rememberSaveable(title) { mutableStateOf(false) }
    TextButton(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .testTag(testTag),
        onClick = { expanded = !expanded },
    ) {
        Text("$title（${permissions.size}）", modifier = Modifier.weight(1f))
        Icon(
            if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = if (expanded) "Collapse $title" else "Expand $title",
        )
    }
    if (expanded) {
        permissions.forEach { PermissionRow(it, onPermissionAction) }
    }
}

@Composable
private fun PermissionRow(
    permission: ClonePermissionSummary,
    onPermissionAction: (ClonePermissionSummary) -> Unit,
) {
    var affectedExpanded by rememberSaveable(permission.permission) { mutableStateOf(false) }
    HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .testTag("permission-row-${permission.permission}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(permission.label, fontWeight = FontWeight.SemiBold)
                Text(
                    permissionStatus(permission),
                    color = if (permission.granted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    permissionScopeLabel(permission.virtualScope),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (permission.action != ClonePermissionAction.NONE) {
                FilledTonalButton(
                    modifier = Modifier.testTag("permission-action-${permission.permission}"),
                    onClick = { onPermissionAction(permission) },
                ) {
                    Text(
                        if (permission.action == ClonePermissionAction.REQUEST_RUNTIME) {
                            "Allow"
                        } else {
                            "Open Settings"
                        },
                    )
                }
            }
        }
        TextButton(onClick = { affectedExpanded = !affectedExpanded }) {
            Text("Affects ${permission.affectedClones.size} clone(s)")
            Icon(
                if (affectedExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
            )
        }
        if (affectedExpanded) {
            permission.affectedClones.forEach { target ->
                Text(
                    "${target.groupName} · ${target.appLabel}",
                    modifier = Modifier.padding(start = 12.dp, bottom = 4.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

private fun permissionStatus(permission: ClonePermissionSummary): String = when {
    permission.virtualScope == ClonePermissionVirtualScope.PLATFORM_EXEMPT -> "Auto-allowed (no setup needed)"
    permission.category == ClonePermissionCategory.AUTOMATIC -> "Auto-granted by system"
    permission.category == ClonePermissionCategory.UNSUPPORTED -> "Cannot grant or unsupported"
    permission.granted -> "Ready"
    else -> "Not granted"
}

private fun permissionScopeLabel(scope: ClonePermissionVirtualScope): String = when (scope) {
    ClonePermissionVirtualScope.SPACE_SCOPED -> "Host granted; customizable per clone"
    ClonePermissionVirtualScope.HOST_SHARED -> "All clones share host system permissions"
    ClonePermissionVirtualScope.PLATFORM_EXEMPT -> "Actual access still follows active runtime permissions"
    ClonePermissionVirtualScope.NOT_SUPPORTED -> "AppTwin does not yet support this host permission"
}

@Composable
private fun SettingsCard(
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                icon()
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column(modifier = Modifier.padding(top = 14.dp), content = { content() })
        }
    }
}
