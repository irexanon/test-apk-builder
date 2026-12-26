package org.apptwin

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apptwin.groups.Group
import org.apptwin.compatibility.CompatibilityLevel
import org.apptwin.groups.GroupAppRemovalResult
import org.apptwin.gms.GmsGroupProductState
import org.apptwin.operations.OperationRecord
import org.apptwin.repair.RepairExecutionResult
import org.apptwin.revision.InstalledAppEntry
import org.apptwin.runtime.GroupAppRuntimeSupport
import org.apptwin.runtime.RuntimeCompatibility
import org.apptwin.spaces.CloneLifecycleState
import org.apptwin.spaces.SpaceStatePolicy
import org.apptwin.usecases.ClearCloneStorageResult
import org.apptwin.usecases.ClearSpaceStorageResult

import kotlinx.coroutines.CoroutineScope

internal class HomeStateOwner(
    private val scope: CoroutineScope,
    private val spaces: SpaceOperations,
    private val clones: CloneOperations,
    private val permissions: ClonePermissionOperations,
    private val snapshots: MainSnapshotOperations,
    private val background: BackgroundRecoveryOperations,
    private val ioDispatcher: CoroutineDispatcher,
    private val session: MainSessionCoordinator,
    private val showMessage: (String) -> Unit,
    private val validatePickerSelection: (List<GroupItem>) -> Unit,
    private val publishSettingsSnapshot: (MainRefreshSnapshot) -> Unit,
    private val presentResolvedDeepLink: (List<GroupItem>, Boolean) -> Unit,
    private val onGroupDeleted: (String) -> Unit,
    private val refreshDetailsIfVisible: () -> Unit,
) {
    private data class Content(
        val isRefreshing: Boolean = true,
        val dataWarnings: List<String> = emptyList(),
        val error: String? = null,
        val createSpaceError: String? = null,
    )
    private val mutableContent = MutableStateFlow(Content())
    private var content: Content
        get() = mutableContent.value
        set(value) { mutableContent.value = value }
    val state: HomeUiState get() = HomeUiState(
        groups = session.state.groups,
        isRefreshing = content.isRefreshing,
        dataWarnings = content.dataWarnings,
        error = content.error,
        createSpaceError = content.createSpaceError,
        isCreatingGroup = session.state.isCreatingGroup,
    )
    val states = combine(mutableContent, session.states) { _, _ -> state }
        .stateIn(scope, SharingStarted.Eagerly, state)
    fun start() { reconcileAndRefresh() }
    fun dismissCreateSpaceError() { content = content.copy(createSpaceError = null) }
    fun showCreateSpaceError(message: String) { content = content.copy(createSpaceError = message) }
    fun refresh() {
        refreshDetailsIfVisible()
        if (session.launchBlockedByRecovery) {
            reconcileAndRefresh()
            return
        }
        val generation = ++session.refreshGeneration
        content = content.copy(isRefreshing = true, error = null)
        scope.launch {
            val groups = loadAndPublishGroups(generation) ?: return@launch
            applyFullRefresh(generation, groups)
        }
    }

    private suspend fun loadAndPublishGroups(generation: Long): MainGroupSnapshot? {
        val snapshot = operationResult {
            withContext(ioDispatcher) { snapshots.loadGroupSnapshot() }
        }.getOrElse { error ->
            if (generation == session.refreshGeneration) {
                content = content.copy(isRefreshing = false, error = "Failed to load space: ${error.operationMessage()}")
                showMessage("Failed to load space: ${error.operationMessage()}")
            }
            return null
        }
        if (generation != session.refreshGeneration) return null
        publishGroups(snapshot)
        return snapshot
    }

    private suspend fun applyFullRefresh(generation: Long, groups: MainGroupSnapshot) {
        if (generation != session.refreshGeneration) return
        val snapshot = operationResult {
            withContext(ioDispatcher) { snapshots.refreshSnapshot(groups) }
        }.getOrElse { error ->
            if (generation == session.refreshGeneration) {
                content = content.copy(isRefreshing = false, error = "Failed to refresh details: ${error.operationMessage()}")
                showMessage("Failed to refresh details: ${error.operationMessage()}")
            }
            return
        }
        if (generation != session.refreshGeneration) return
        val entriesByPackage = snapshot.entries.associateBy(InstalledAppEntry::packageName)
        val appItems = snapshot.entries.map { entry ->
            val active = snapshot.activeRevisions[entry.packageName]
            AppItem(
                entry = entry,
                isSynced = active?.versionCode == entry.versionCode,
                activeVersionCode = active?.versionCode,
                groupCount = snapshot.groups.count { it.contains(entry.packageName) },
                compatibility = if (
                    GroupAppRuntimeSupport.compatibility(
                        entry.packageName,
                        entry.versionCode,
                        android.os.Build.VERSION.SDK_INT,
                    ) == RuntimeCompatibility.VERIFIED
                ) CompatibilityLevel.PARTIAL else CompatibilityLevel.UNTESTED,
            )
        }
        val groupItems = buildGroupItems(
            groups = snapshot.groups,
            operations = snapshot.operations,
            entriesByPackage = entriesByPackage,
            permissions = snapshot.permissions,
            gmsCompatibility = snapshot.gmsCompatibility,
            enrichmentComplete = true,
        )
        val warningsChanged = snapshot.dataWarnings != content.dataWarnings
        validatePickerSelection(groupItems)
        session.update { it.copy(apps = appItems, groups = groupItems) }
        content = content.copy(
            isRefreshing = false,
            dataWarnings = snapshot.dataWarnings,
            error = if (groupItems.isEmpty() && snapshot.dataWarnings.isNotEmpty()) {
                "Some space data unreadable; original data preserved"
            } else null,
        )
        publishSettingsSnapshot(snapshot)
        presentResolvedDeepLink(groupItems, false)
        if (snapshot.dataWarnings.isNotEmpty() && warningsChanged) {
            showMessage("Detected ${snapshot.dataWarnings.size} data integrity warning(s); original data preserved")
        }
        session.resolvePendingLaunch(groupItems, ::refresh)
    }

    private fun publishGroups(snapshot: MainGroupSnapshot) {
        val groupItems = buildGroupItems(
            groups = snapshot.groups,
            operations = snapshot.operations,
            entriesByPackage = emptyMap(),
            permissions = emptyMap(),
            gmsCompatibility = emptyMap(),
            enrichmentComplete = false,
        )
        val warningsChanged = snapshot.dataWarnings != content.dataWarnings
        validatePickerSelection(groupItems)
        session.update { it.copy(groups = groupItems) }
        content = content.copy(dataWarnings = snapshot.dataWarnings, isRefreshing = true)
        if (snapshot.dataWarnings.isNotEmpty() && warningsChanged) {
            showMessage("Detected ${snapshot.dataWarnings.size} data integrity warning(s); original data preserved")
        }
    }

    private fun buildGroupItems(
        groups: List<Group>,
        operations: List<OperationRecord>,
        entriesByPackage: Map<String, InstalledAppEntry>,
        permissions: Map<String, ClonePermissionState>,
        gmsCompatibility: Map<String, GmsGroupProductState>,
        enrichmentComplete: Boolean,
    ): List<GroupItem> = groups.sortedByDescending(Group::createdAtEpochMillis).map { group ->
        val spaceState = SpaceStatePolicy.assess(group, operations)
        val cloneStates = spaceState.clones.associateBy { it.packageName }
        GroupItem(
            groupId = group.id,
            name = group.name,
            health = group.health,
            lifecycle = spaceState.lifecycle,
            gmsCompatibility = gmsCompatibility[group.id],
            apps = group.apps.map { app ->
                val source = entriesByPackage[app.packageName]
                GroupAppItem(
                    groupId = group.id,
                    groupName = group.name,
                    groupHealth = group.health,
                    app = app,
                    appLabel = source?.label ?: app.packageName,
                    versionName = source?.versionName.orEmpty(),
                    sourceInstalled = source != null,
                    launchStatus = if (enrichmentComplete) {
                        launchStatus(source?.versionCode)
                    } else {
                        SOURCE_SYNC_PENDING
                    },
                    lifecycle = cloneStates.getValue(app.packageName).lifecycle,
                    cameraGranted = permissions["${group.id}:${app.packageName}"]?.cameraGranted == true,
                    microphoneGranted = permissions["${group.id}:${app.packageName}"]
                        ?.microphoneGranted == true,
                )
            },
        )
    }

    fun reconcileGoogleAfterCommit() {
        scope.launch {
            // Messaging is separate from verified local space initialization. Its supervisor
            // reports connection evidence and bounded failures; it never rolls back committed data.
            operationResult { withContext(ioDispatcher) { background.reconcileGms() } }
            refresh()
        }
    }

    fun createGroup(name: String) {
        if (
            session.state.isCreatingGroup ||
            session.state.isSpaceActionBusy ||
            session.state.isCreatingSpaceFromBackup ||
            session.state.archiveBusyGroupId != null
        ) return
        session.update { it.copy(isCreatingGroup = true) }
        scope.launch {
            val result = try {
                operationResult {
                    withContext(ioDispatcher) { spaces.createGroup(name) }
                }
            } finally {
                session.update { it.copy(isCreatingGroup = false) }
            }
            result.onSuccess { group ->
                showMessage("Created \"${group.name}\"")
                refresh()
                reconcileGoogleAfterCommit()
            }.onFailure { error -> content = content.copy(createSpaceError = "Failed to create space: ${error.operationMessage()}") }
        }
    }

    fun renameGroup(groupId: String, name: String) {
        scope.launch {
            val result = operationResult {
                withContext(ioDispatcher) { spaces.renameGroup(groupId, name) }
            }
            result.onSuccess { renamed ->
                if (renamed == null) showMessage("This space was not found")
                else {
                    showMessage("Renamed to \"${renamed.name}\"")
                    refresh()
                }
            }.onFailure { error -> showMessage("Rename failed: ${error.operationMessage()}") }
        }
    }

    fun deleteGroup(groupId: String) {
        if (
            session.state.busyGroupId != null ||
            session.state.archiveBusyGroupId != null ||
            session.state.isCreatingSpaceFromBackup ||

            session.state.uninstallingAppKey != null ||
            session.state.clearingStorageAppKey != null ||
            session.state.clearingStorageGroupId != null
        ) return
        session.update { it.copy(busyGroupId = groupId) }
        scope.launch {
            val result = try {
                operationResult {
                    withContext(ioDispatcher) { spaces.deleteGroup(groupId) }
                }
            } finally {
                session.update { it.copy(busyGroupId = null) }
            }
            result.onSuccess { deletion ->
                when (deletion) {
                    DeleteGroupResult.NotFound -> showMessage("This space was not found")
                    is DeleteGroupResult.Deleted -> {
                        val warning = deletion.cleanupWarning
                            ?.let { "; however $it" }
                            .orEmpty()
                        showMessage(
                            "Deleted \"${deletion.group.name}\" and all its data$warning",
                        )
                    }
                }
                if (deletion is DeleteGroupResult.Deleted) {
                    onGroupDeleted(groupId)
                }
                refresh()
            }.onFailure { error ->
                showMessage("Failed to delete space: ${error.operationMessage()}")
                refresh()
            }
        }
    }

    fun uninstallGroupApp(item: GroupAppItem) {
        if (
            session.state.uninstallingAppKey != null ||
            session.state.launchingAppKey != null ||
            session.state.clearingStorageGroupId != null ||
            session.state.busyGroupId != null ||
            session.state.busyPackageName != null
        ) return
        session.update { it.copy(uninstallingAppKey = item.launchKey) }
        scope.launch {
            val result = try {
                operationResult {
                    withContext(ioDispatcher) { clones.uninstallGroupApp(item) }
                }.getOrElse { error ->
                    GroupAppRemovalResult.Failed(error.operationMessage(), error)
                }
            } finally {
                session.update { it.copy(uninstallingAppKey = null) }
            }
            when (result) {
                is GroupAppRemovalResult.Succeeded ->
                    showMessage("Uninstalled ${item.appLabel} from \"${item.groupName}\"")
                GroupAppRemovalResult.AlreadyAbsent ->
                    showMessage("${item.appLabel} is no longer in \"${item.groupName}\"")
                is GroupAppRemovalResult.Failed ->
                    showMessage("Uninstall failed: ${result.reason}")
            }
            refresh()
        }
    }

    fun clearGroupAppStorage(item: GroupAppItem) {
        if (
            session.state.clearingStorageAppKey != null ||
            session.state.clearingStorageGroupId != null ||
            session.state.uninstallingAppKey != null ||
            session.state.launchingAppKey != null ||
            session.state.busyGroupId != null ||
            session.state.busyPackageName != null
        ) return
        session.update { it.copy(clearingStorageAppKey = item.launchKey) }
        scope.launch {
            val result = try {
                operationResult {
                    withContext(ioDispatcher) { clones.clearGroupAppStorage(item) }
                }.getOrElse(ClearCloneStorageResult::Failed)
            } finally {
                session.update { it.copy(clearingStorageAppKey = null) }
            }
            when (result) {
                ClearCloneStorageResult.Cleared ->
                    showMessage("Cleared clone data for ${item.appLabel}")
                ClearCloneStorageResult.SpaceNotFound -> showMessage("This space was not found")
                ClearCloneStorageResult.CloneNotFound -> showMessage("This cloned app was not found")
                ClearCloneStorageResult.SpaceUnavailable ->
                    showMessage("Cannot clear data in \"${item.groupName}\" right now")
                is ClearCloneStorageResult.Failed ->
                    showMessage("Failed to clear data: ${result.error.operationMessage()}")
            }
            refresh()
        }
    }

    fun clearAllGroupAppData(groupId: String) {
        val group = session.state.groups.firstOrNull { it.groupId == groupId }
            ?: run {
                showMessage("This space was not found")
                return
            }
        if (
            session.state.clearingStorageGroupId != null ||
            session.state.clearingStorageAppKey != null ||
            session.state.uninstallingAppKey != null ||
            session.state.launchingAppKey != null ||
            session.state.busyGroupId != null ||
            session.state.busyPackageName != null
        ) return
        session.update { it.copy(clearingStorageGroupId = groupId) }
        scope.launch {
            val result = try {
                operationResult {
                    withContext(ioDispatcher) { spaces.clearGroupStorage(groupId) }
                }.getOrElse(ClearSpaceStorageResult::Failed)
            } finally {
                session.update { it.copy(clearingStorageGroupId = null) }
            }
            when (result) {
                is ClearSpaceStorageResult.Cleared -> {
                    val message = if (result.clearedCloneCount == 0) {
                        "No app data to clear in \"${group.name}\""
                    } else {
                        "Cleared data for ${result.clearedCloneCount} app(s) in \"${group.name}\""
                    }
                    showMessage(message)
                }
                is ClearSpaceStorageResult.PartiallyCleared -> {
                    val appLabel = group.apps.firstOrNull {
                        it.app.packageName == result.failedPackageName
                    }?.appLabel ?: result.failedPackageName
                    showMessage(
                        "Cleared data for ${result.clearedCloneCount} app(s) in \"${group.name}\"; " +
                            "Failed to clear $appLabel: ${result.error.operationMessage()}",
                    )
                }
                ClearSpaceStorageResult.SpaceNotFound -> showMessage("This space was not found")
                ClearSpaceStorageResult.SpaceUnavailable ->
                    showMessage("Cannot clear data for \"${group.name}\" right now")
                is ClearSpaceStorageResult.Failed ->
                    showMessage("Failed to clear app data for \"${group.name}\": ${result.error.operationMessage()}")
            }
            refresh()
        }
    }

    fun createShortcut(item: GroupAppItem) {
        if (session.state.shortcutAppKey != null) return
        session.update { it.copy(shortcutAppKey = item.launchKey) }
        scope.launch {
            val result = try {
                operationResult {
                    withContext(ioDispatcher) { clones.createShortcut(item) }
                }.getOrElse { error -> ShortcutCreationResult.Failed(error.operationMessage()) }
            } finally {
                session.update { it.copy(shortcutAppKey = null) }
            }
            when (result) {
                ShortcutCreationResult.Requested ->
                    showMessage("Confirm shortcut creation for \"${item.groupName} ${item.appLabel}\" in your launcher")
                ShortcutCreationResult.Updated ->
                    showMessage("Updated shortcut for \"${item.groupName} ${item.appLabel}\"")
                ShortcutCreationResult.Unsupported ->
                    showMessage("Current launcher does not support pinned shortcuts")
                is ShortcutCreationResult.Failed ->
                    showMessage("Failed to create shortcut: ${result.reason}")
            }
        }
    }

    fun repairClone(item: GroupAppItem) {
        if (session.state.repairingAppKey != null || session.state.launchingAppKey != null) return
        session.update { it.copy(repairingAppKey = item.launchKey) }
        scope.launch {
            val result = try {
                operationResult {
                    withContext(ioDispatcher) { clones.repairClone(item) }
                }.getOrElse { error ->
                    RepairExecutionResult.Failed("REPAIR_FAILED", error)
                }
            } finally {
                session.update { it.copy(repairingAppKey = null) }
            }
            when (result) {
                RepairExecutionResult.Completed ->
                    showMessage("${item.appLabel} resynced; login and data preserved")
                RepairExecutionResult.ActionUnavailable ->
                    showMessage("Reinstall the original app on your device before repairing")
                RepairExecutionResult.DestructiveConfirmationRequired ->
                    showMessage("This repair deletes data and requires confirmation")
                is RepairExecutionResult.Failed ->
                    showMessage("Repair failed: ${result.code}")
            }
            refresh()
        }
    }

    fun setClonePermission(item: GroupAppItem, permission: String, granted: Boolean) {
        scope.launch {
            val updated = operationResult {
                withContext(ioDispatcher) {
                    permissions.setClonePermission(item, permission, granted)
                }
            }.getOrElse { false }
            if (updated) {
                showMessage(
                    "${item.appLabel} ${permissionLabel(permission)} ${if (granted) "allowed" else "denied"}",
                )
            } else {
                showMessage("Failed to update ${permissionLabel(permission)} for ${item.appLabel}")
            }
            refresh()
        }
    }

    private fun launchStatus(versionCode: Long?): String = when {
        versionCode == null -> "Source app removed"
        else -> "Available"
    }

    private fun permissionLabel(permission: String): String = when (permission) {
        android.Manifest.permission.CAMERA -> "Camera Permission"
        android.Manifest.permission.RECORD_AUDIO -> "Microphone Permission"
        else -> "Permissions"
    }
    private fun reconcileAndRefresh() = session.reconcile(
        onStart = { content = content.copy(isRefreshing = true, error = null) },
        loadAndPublishGroups = ::loadAndPublishGroups,
        applyFullRefresh = ::applyFullRefresh,
        validatePickerSelection = validatePickerSelection,
        refresh = ::refresh,
    )
}
