package org.apptwin.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.apptwin.AppItem
import org.apptwin.GroupItem
import org.apptwin.MainUiState
import org.apptwin.PickerUiState
import org.apptwin.MainSessionUiState
import org.apptwin.compatibility.CompatibilityLevel

private val guaranteedAppPickerIconPackages = setOf(
    "jp.naver.line.android",
    "com.shopee.tw",
    "com.discord",
)

internal fun shouldUseColorIconInAppPicker(packageName: String): Boolean =
    packageName in guaranteedAppPickerIconPackages

@Composable
fun AppPickerScreen(
    state: MainUiState,
    group: GroupItem,
    onSelect: (AppItem) -> Unit,
) {
    AppPickerScreen(
        state = PickerUiState(appPickerGroupId = state.appPickerGroupId, apps = state.apps, groups = state.groups, isRefreshing = state.isRefreshing),
        session = MainSessionUiState(busyPackageName = state.busyPackageName),
        group = group,
        onSelect = onSelect,
    )
}

@Composable
fun AppPickerScreen(
    state: PickerUiState,
    session: MainSessionUiState = MainSessionUiState(),
    group: GroupItem,
    onSelect: (AppItem) -> Unit,
) {
    var query by rememberSaveable(group.groupId) { mutableStateOf("") }
    val filteredApps = remember(state.apps, group.apps, query) {
        val needle = query.trim()
        state.apps.filter { app ->
            !group.contains(app.entry.packageName) &&
                (
                    needle.isEmpty() ||
                        app.entry.label.contains(needle, ignoreCase = true) ||
                        app.entry.packageName.contains(needle, ignoreCase = true)
                    )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("app-picker-list"),
        contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        "Add to \"${group.name}\"",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Clone apps installed on your device without touching original data. Only apps not yet in this space are shown.",
                        modifier = Modifier.padding(top = 7.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.82f),
                    )
                }
            }
        }
        item {
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Text("Search app or package name") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            )
        }
        if (filteredApps.isEmpty() && !state.isRefreshing) {
            item {
                Text(
                    if (query.isBlank()) "All available apps are already in this space" else "No apps matching \"$query\"",
                    modifier = Modifier.padding(vertical = 32.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(filteredApps, key = { it.entry.packageName }) { app ->
            AppPickerItem(
                app = app,
                isBusy = session.busyPackageName == app.entry.packageName,
                enabled = session.busyPackageName == null,
                onClick = { onSelect(app) },
            )
        }
    }
}

@Composable
private fun AppPickerItem(
    app: AppItem,
    isBusy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column {
        ListItem(
            modifier = Modifier
                .testTag("app-picker-${app.entry.packageName}")
                .clickable(enabled = enabled, onClick = onClick),
            leadingContent = {
                AppIcon(
                    packageName = app.entry.packageName,
                    size = 52.dp,
                    grayscale = !shouldUseColorIconInAppPicker(app.entry.packageName),
                )
            },
            headlineContent = {
                Text(
                    app.entry.label,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            supportingContent = {
                Column {
                    Text(
                        app.entry.packageName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        modifier = Modifier.padding(top = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (app.isSynced) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(
                            buildString {
                                append(
                                    when {
                                        app.isSynced -> "Version synced"
                                        app.activeVersionCode != null -> "Update Sync Needed"
                                        else -> "Syncs on first launch"
                                    },
                                )
                                append(" · ")
                                append(compatibilityLabel(app.compatibility))
                                if (app.groupCount > 0) append(" · Added to ${app.groupCount} space(s)")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (app.isSynced) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            },
            trailingContent = {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        Icons.Default.AddCircle,
                        contentDescription = "Add to Space",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            },
        )
        HorizontalDivider(
            modifier = Modifier.padding(start = 68.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        )
    }
}

private fun compatibilityLabel(level: CompatibilityLevel): String = when (level) {
    CompatibilityLevel.VERIFIED -> "Verified"
    CompatibilityLevel.BASIC -> "Basic compat"
    CompatibilityLevel.PARTIAL -> "Launch verified; some features limited"
    CompatibilityLevel.UNSUPPORTED -> "Not supported yet"
    CompatibilityLevel.UNTESTED -> "Unverified"
}
