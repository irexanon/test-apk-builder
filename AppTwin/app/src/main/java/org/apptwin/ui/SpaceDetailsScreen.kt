package org.apptwin.ui

import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.apptwin.GroupAppItem
import org.apptwin.GroupItem
import org.apptwin.archive.SpaceBackupEntry
import java.text.DateFormat
import java.util.Date

/** Presentation-only values. Runtime and host grants must both be true for effective access. */
data class SpacePermissionRow(
    val permission: String,
    val label: String,
    val app: GroupAppItem,
    val allowed: Boolean,
    val hostGranted: Boolean,
    val platformExempt: Boolean = false,
)
data class SpaceAccountRow(val name: String, val type: String, val syncAuthorities: List<String>, val syncStatus: String)
data class SpaceAuthenticatorRow(val type: String, val label: String)

@Composable
fun SpaceDetailsScreen(
    state: org.apptwin.SpaceDetailsUiState,
    session: org.apptwin.MainSessionUiState = org.apptwin.MainSessionUiState(),
    group: GroupItem,
    globalBackupLocation: String?,
    onRefresh: () -> Unit,
    onSetPermission: (GroupAppItem, String, Boolean) -> Unit,
    onAddAccount: (String) -> Unit,
    onRemoveAccount: (SpaceAccountRow) -> Unit,
    onSynchronizeAccount: (SpaceAccountRow, String) -> Unit,
    onCreateFromBackup: (SpaceBackupEntry) -> Unit,
    onDeleteBackup: (SpaceBackupEntry) -> Unit,
    onExport: () -> Unit,
    onOpenGlobalSettings: () -> Unit,
    onRename: (String) -> Unit,
    onClearAllAppData: () -> Unit,
    onDeleteSpace: () -> Unit,
    backgroundServiceState: org.apptwin.runtime.BackgroundServiceState = org.apptwin.runtime.BackgroundServiceState(),
    onRetryBackground: () -> Unit = {},
) {
    val details = state.spaceDetails?.takeIf { it.groupId == group.groupId }
    SpaceDetailsScreen(
        storage = details?.storage?.let { listOf("App Data" to it.appDataBytes, "Cache" to it.cacheBytes, "Shared Files" to it.sharedFilesBytes, "Google Services Data" to it.googleDataBytes) }.orEmpty(),
        permissions = details?.permissions.orEmpty().filter { it.controllable || it.platformExempt }.flatMap { permission ->
            permission.apps.mapNotNull { target -> group.apps.firstOrNull { it.app.packageName == target.packageName }?.let { app ->
                SpacePermissionRow(permission.permission, permission.label, app, target.granted, permission.hostGranted, permission.platformExempt)
            } }
        },
        accounts = details?.accounts.orEmpty().map { SpaceAccountRow(it.name, it.type, it.syncAuthorities, it.syncStatus) },
        authenticators = details?.accountTypes.orEmpty().map { SpaceAuthenticatorRow(it.type, it.label) },
        backups = details?.backups.orEmpty(),
        loading = state.isLoadingSpaceDetails,
        busy = session.isSpaceActionBusy || session.busyGroupId != null || session.clearingStorageGroupId != null || session.archiveBusyGroupId != null || session.isCreatingSpaceFromBackup,
        error = state.spaceDetailsError,
        backgroundHealth = state.spaceBackgroundHealth?.takeIf { it.groupId == group.groupId },
        backgroundRetrying = state.isSpaceBackgroundRetrying,
        group = group,
        globalBackupLocation = globalBackupLocation ?: details?.backupLocation,
        onRefresh = onRefresh,
        onSetPermission = onSetPermission,
        onAddAccount = onAddAccount,
        onRemoveAccount = onRemoveAccount,
        onSynchronizeAccount = onSynchronizeAccount,
        onCreateFromBackup = onCreateFromBackup,
        onDeleteBackup = onDeleteBackup,
        onExport = onExport,
        onOpenGlobalSettings = onOpenGlobalSettings,
        onRename = onRename,
        onClearAllAppData = onClearAllAppData,
        onDeleteSpace = onDeleteSpace,
        backgroundServiceState = backgroundServiceState,
        onRetryBackground = onRetryBackground,
    )
}

@Composable
fun SpaceDetailsScreen(
    group: GroupItem,
    storage: List<Pair<String, Long>>,
    permissions: List<SpacePermissionRow>,
    accounts: List<SpaceAccountRow>,
    authenticators: List<SpaceAuthenticatorRow>,
    backups: List<SpaceBackupEntry>,
    loading: Boolean,
    busy: Boolean,
    error: String?,
    globalBackupLocation: String?,
    onRefresh: () -> Unit,
    onSetPermission: (GroupAppItem, String, Boolean) -> Unit,
    onAddAccount: (String) -> Unit,
    onRemoveAccount: (SpaceAccountRow) -> Unit,
    onSynchronizeAccount: (SpaceAccountRow, String) -> Unit,
    onCreateFromBackup: (SpaceBackupEntry) -> Unit,
    onDeleteBackup: (SpaceBackupEntry) -> Unit,
    onExport: () -> Unit,
    onOpenGlobalSettings: () -> Unit,
    onRename: (String) -> Unit,
    onClearAllAppData: () -> Unit,
    onDeleteSpace: () -> Unit,
    backgroundServiceState: org.apptwin.runtime.BackgroundServiceState = org.apptwin.runtime.BackgroundServiceState(),
    backgroundHealth: org.apptwin.SpaceBackgroundHealth? = null,
    backgroundRetrying: Boolean = false,
    onRetryBackground: () -> Unit = {},
) {
    var section by rememberSaveable(group.groupId) { mutableStateOf("overview") }
    BackHandler(enabled = section != "overview") { section = "overview" }
    var rename by rememberSaveable { mutableStateOf(false) }
    var clear by rememberSaveable { mutableStateOf(false) }
    var delete by rememberSaveable { mutableStateOf(false) }
    var export by rememberSaveable { mutableStateOf(false) }
    var addAccount by rememberSaveable { mutableStateOf(false) }
    var removeAccount by remember { mutableStateOf<SpaceAccountRow?>(null) }
    var deleteBackup by remember { mutableStateOf<SpaceBackupEntry?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("space-details"),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(group.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("${group.apps.size} app(s) · Google services required by space", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("space-details-error"))
                TextButton(onClick = onRefresh, enabled = !busy) { Text("Reload") }
            }
        }
        if (section != "overview") item {
            TextButton(onClick = { section = "overview" }, modifier = Modifier.testTag("space-details-overview")) { Text("Back to Dashboard") }
        }
        when (section) {
            "overview" -> {
                item { SpaceBackgroundCard(backgroundServiceState, backgroundHealth, backgroundRetrying, onRetryBackground) }
                item { DetailCard("Storage", "space-details-storage") {
                    Text(if (loading) "Calculating…" else if (error != null) "Cannot calculate usage" else formatSpaceBytes(storage.sumOf { it.second }), style = MaterialTheme.typography.headlineMedium)
                    TextButton(onClick = { section = "storage" }) { Text("View Usage") }
                } }
                item { DetailCard("Permissions", "space-details-permissions") {
                    Text(if (loading) "Loading…" else "${permissions.count { it.allowed && it.hostGranted }} / ${permissions.size} app permissions allowed")
                    TextButton(onClick = { section = "permissions" }) { Text("Manage Apps by Permission") }
                } }
                item { DetailCard("Accounts", "space-details-accounts") {
                    Text(if (loading) "Loading…" else "${accounts.size} AccountManager account(s)")
                    TextButton(onClick = { section = "accounts" }) { Text("Manage Accounts") }
                } }
                item { DetailCard("Backup", "space-details-backups") {
                    Text(if (loading) "Loading…" else "${backups.size} backup(s)")
                    TextButton(onClick = { section = "backups" }) { Text("Manage Backups") }
                } }
                item { DetailCard("Space Management", "space-details-management") {
                    TextButton(onClick = { rename = true }, enabled = !busy, modifier = Modifier.testTag("space-rename")) { Text("Rename") }
                    TextButton(onClick = { clear = true }, enabled = !busy && group.apps.isNotEmpty(), modifier = Modifier.testTag("space-clear-data")) { Text("Clear All App Data") }
                    TextButton(onClick = { delete = true }, enabled = !busy, modifier = Modifier.testTag("space-delete")) { Text("Delete Space", color = MaterialTheme.colorScheme.error) }
                } }
            }
            "storage" -> item { DetailCard("Storage", "space-storage-page") {
                storage.forEach { (label, bytes) -> Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(label, Modifier.weight(1f)); Text(formatSpaceBytes(bytes))
                } }
                Text("Shared APKs and exported backups are counted separately.", style = MaterialTheme.typography.bodySmall)
            } }
            "permissions" -> {
                item { Text("Denying or revoking permissions stops affected apps in this space. Denying photos does not affect explicitly picked files.", style = MaterialTheme.typography.bodySmall) }
                item { SystemPermissionSettingsCard() }
                permissions.groupBy { it.label }.forEach { (label, rows) -> item {
                    DetailCard(label, "space-permission-group-${rows.first().permission}") {
                        if (rows.first().permission == android.Manifest.permission.ACCESS_COARSE_LOCATION) {
                            Text("Approximate location uses Android location; some Google-location apps need precise location.", style = MaterialTheme.typography.bodySmall)
                        }
                        rows.forEach { row -> Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(row.app.appLabel, fontWeight = FontWeight.SemiBold)
                                Text(when { row.platformExempt -> "Auto-allowed (no setup needed)"; !row.allowed -> "Denied in this space"; !row.hostGranted -> "AppTwin system permission not granted"; else -> "Allow Access" }, style = MaterialTheme.typography.bodySmall)
                            }
                            if (!row.platformExempt) Switch(checked = row.allowed, enabled = !busy,
                                onCheckedChange = { onSetPermission(row.app, row.permission, it) },
                                modifier = Modifier.testTag("space-permission-${row.permission}-${row.app.launchKey}"))
                        } }
                    }
                } }
                if (permissions.isEmpty()) item { Text("No apps in this space declare manageable permissions yet.") }
            }
            "accounts" -> {
                item { FilledTonalButton(onClick = { addAccount = true }, enabled = !busy && authenticators.isNotEmpty(), modifier = Modifier.testTag("space-account-add")) { Text("Add Account") } }
                if (authenticators.isEmpty()) item { Text("No account services available in this space. Add an app that provides AccountManager first.") }
                if (accounts.isEmpty()) item { Text("No AccountManager accounts yet. Manage in-app logins inside each app.") }
                accounts.forEach { account -> item { DetailCard(account.name, "space-account-${account.type}-${account.name}") {
                    Text(authenticators.firstOrNull { it.type == account.type }?.label ?: account.type, style = MaterialTheme.typography.bodySmall)
                    Text(account.syncStatus, style = MaterialTheme.typography.bodySmall)
                    account.syncAuthorities.forEach { authority ->
                        TextButton(onClick = { onSynchronizeAccount(account, authority) }, enabled = !busy,
                            modifier = Modifier.testTag("space-account-sync-${account.type}-$authority")) { Text("Sync Now · $authority") }
                    }
                    TextButton(onClick = { removeAccount = account }, enabled = !busy, modifier = Modifier.testTag("space-account-remove-${account.type}-${account.name}")) { Text("Remove Account") }
                } } }
            }
            "backups" -> {
                item { DetailCard("Backup Location", "space-backup-location") {
                    Text(backupLocationLabel(globalBackupLocation) ?: "Global backup location not set", style = MaterialTheme.typography.bodySmall)
                    Text("All spaces follow Global settings.")
                    TextButton(onClick = onOpenGlobalSettings) { Text("Go to Global Settings") }
                    FilledTonalButton(onClick = { export = true }, enabled = !busy && globalBackupLocation != null, modifier = Modifier.testTag("space-backup-export")) { Text("Create Backup") }
                } }
                if (backups.isEmpty()) item { Text("No backups for this space yet.") }
                backups.forEach { backup -> item { DetailCard(backup.spaceName, "space-backup-${backup.id}") {
                    Text("${formatSpaceBytes(backup.bytes)} · ${DateFormat.getDateTimeInstance().format(Date(backup.createdAt))}")
                    if (!backup.accessible) Text("Cannot access; file may have moved, been deleted, or lost permission.", color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { onCreateFromBackup(backup) }, enabled = !busy && backup.accessible, modifier = Modifier.testTag("space-backup-create-${backup.id}")) { Text("Restore from Backup") }
                    TextButton(onClick = { deleteBackup = backup }, enabled = !busy && backup.accessible, modifier = Modifier.testTag("space-backup-delete-${backup.id}")) { Text("Delete Backup Permanently", color = MaterialTheme.colorScheme.error) }
                } } }
            }
        }
    }
    if (rename) RenameGroupDialog(group, { rename = false }, { onRename(it); rename = false })
    if (clear) ClearAllSpaceDataDialog(group, busy, { clear = false }, { onClearAllAppData(); clear = false })
    if (delete) DeleteSpaceDialog(group, { delete = false }, { onDeleteSpace(); delete = false })
    if (export) ExportSpaceArchiveDialog(group, { export = false }, { onExport(); export = false })
    if (addAccount) AlertDialog(onDismissRequest = { addAccount = false }, title = { Text("Add Account") }, text = {
        Column { authenticators.forEach { authenticator -> TextButton(onClick = { addAccount = false; onAddAccount(authenticator.type) }, modifier = Modifier.testTag("space-authenticator-${authenticator.type}")) { Text(authenticator.label) } } }
    }, confirmButton = {}, dismissButton = { TextButton(onClick = { addAccount = false }) { Text("Cancel") } })
    removeAccount?.let { account -> AlertDialog(onDismissRequest = { removeAccount = null }, title = { Text("Remove Account?") }, text = { Text("Removes ${account.name} from this space; other spaces are unaffected.") }, confirmButton = {
        TextButton(onClick = { removeAccount = null; onRemoveAccount(account) }, modifier = Modifier.testTag("confirm-remove-space-account")) { Text("Remove") }
    }, dismissButton = { TextButton(onClick = { removeAccount = null }) { Text("Cancel") } }) }
    deleteBackup?.let { backup -> AlertDialog(modifier = Modifier.testTag("delete-backup-dialog"), onDismissRequest = { deleteBackup = null }, title = { Text("Delete backup permanently?") }, text = { Text("Permanently deletes this ${formatSpaceBytes(backup.bytes)} backup file. Cannot be undone; existing spaces are unaffected.") }, confirmButton = {
        TextButton(onClick = { deleteBackup = null; onDeleteBackup(backup) }, modifier = Modifier.testTag("confirm-delete-backup")) { Text("Delete Permanently", color = MaterialTheme.colorScheme.error) }
    }, dismissButton = { TextButton(onClick = { deleteBackup = null }) { Text("Cancel") } }) }
}

@Composable
private fun SystemPermissionSettingsCard() {
    val context = androidx.compose.ui.platform.LocalContext.current
    fun open(permission: String?) {
        val packageUri = Uri.parse("package:${context.packageName}")
        val appDetails = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
        val preferred = permission?.let {
            val destination = org.apptwin.permissions.permissionSettingsDestination(it)
            android.content.Intent(destination.action).apply { if (destination.packageScoped) data = packageUri }
        } ?: appDetails
        runCatching { context.startActivity(preferred) }
            .recoverCatching { context.startActivity(appDetails) }
    }
    DetailCard("AppTwin System Permissions", "space-permission-system-settings") {
        TextButton(onClick = { open(null) }, modifier = Modifier.testTag("space-permission-open-app-settings")) { Text("App Permissions") }
        TextButton(onClick = {
            runCatching { context.startActivity(android.content.Intent("android.settings.SPECIAL_ACCESS_SETTINGS")) }
                .recoverCatching { open(null) }
        }, modifier = Modifier.testTag("space-permission-open-special-access")) { Text("Special App Access") }
    }
}

@Composable
private fun DetailCard(title: String, tag: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth().testTag(tag)) { Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        content()
    } }
}
internal fun formatSpaceBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format("%.1f KB", bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 -> String.format("%.1f MB", bytes / (1024.0 * 1024))
    else -> String.format("%.1f GB", bytes / (1024.0 * 1024 * 1024))
}

/** Human-facing folder path; the persisted SAF URI remains the operation target. */
internal fun backupLocationLabel(location: String?): String? {
    if (location == null) return null
    val documentId = runCatching { DocumentsContract.getTreeDocumentId(Uri.parse(location)) }.getOrNull()
        ?: return "Backup folder selected"
    val volume = documentId.substringBefore(':')
    val folder = documentId.substringAfter(':', "").trim('/')
    val storage = if (volume == "primary") "Internal Storage" else "Storage $volume"
    return if (folder.isEmpty()) storage else "$storage / $folder"
}

@Composable
internal fun SpaceBackgroundCard(
    setting: org.apptwin.runtime.BackgroundServiceState,
    health: org.apptwin.SpaceBackgroundHealth?,
    retrying: Boolean,
    retry: () -> Unit,
) {
    val enabled = setting.loaded && setting.enabled && !setting.busy
    val recovering = retrying || health?.recovering == true
    val off = setting.loaded && !setting.enabled
    val alpha = if (enabled) 1f else 0.45f
    Card(Modifier.fillMaxWidth().testTag("space-background-card").semantics { if (!enabled) disabled() }.graphicsLayer { this.alpha = alpha }) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text("Background Service", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(when { off -> "Disabled"; !enabled -> "Loading…"; recovering -> "Restoring…"; health?.healthy == true -> "Normal"; health?.microg == org.apptwin.SpaceBackgroundStatus.SUCCESS && health.tcp == org.apptwin.SpaceBackgroundStatus.SUCCESS && !health.sessionVerified && health.error == null -> "Not confirmed"; health?.retryable == true -> "Error"; else -> "Not confirmed" }, Modifier.testTag("space-background-summary"))
            }
            fun label(status: org.apptwin.SpaceBackgroundStatus?, success: String, failure: String, starting: String): String = when {
                off -> "Disabled"
                !enabled -> "Not confirmed"
                status == org.apptwin.SpaceBackgroundStatus.SUCCESS -> success
                status == org.apptwin.SpaceBackgroundStatus.STARTING -> starting
                status == org.apptwin.SpaceBackgroundStatus.FAILED -> failure
                status == org.apptwin.SpaceBackgroundStatus.DISABLED -> "Disabled"
                else -> "Not confirmed"
            }
            Row(Modifier.fillMaxWidth()) { Text("microG", Modifier.weight(1f)); Text(label(health?.microg, "Launched", "Launch failed", "Launching…"), Modifier.testTag("space-background-microg")) }
            Row(Modifier.fillMaxWidth()) { Text("TCP Connection", Modifier.weight(1f)); Text(if (recovering && enabled) "Connecting…" else label(health?.tcp, "Connected", "Disconnected", "Connecting…"), Modifier.testTag("space-background-tcp")) }
            if (off) Text("Enable Background Service in Settings.", style = MaterialTheme.typography.bodySmall)
            else if (enabled) {
                health?.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (health?.tcp == org.apptwin.SpaceBackgroundStatus.SUCCESS && !health.sessionVerified && health.error == null) Text("TCP connected; push sign-in not yet confirmed.", style = MaterialTheme.typography.bodySmall)
                if ((health?.checkedAtMillis ?: 0) > 0) Text("Last checked: ${java.text.DateFormat.getTimeInstance().format(java.util.Date(health!!.checkedAtMillis))}", style = MaterialTheme.typography.bodySmall)
            }
            if (off || recovering || health?.retryable == true) TextButton(onClick = retry,
                enabled = enabled && !recovering && health?.retryable == true,
                modifier = Modifier.testTag("space-background-retry")) {
                Text(if (recovering) "Connecting…" else if (health?.microg == org.apptwin.SpaceBackgroundStatus.FAILED) "Restart" else "Reconnect")
            }
        }
    }
}
