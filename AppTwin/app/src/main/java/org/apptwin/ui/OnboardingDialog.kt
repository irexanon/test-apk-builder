package org.apptwin.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun OnboardingDialog(onContinue: () -> Unit) {
    AlertDialog(
        modifier = Modifier.testTag("onboarding-dialog"),
        onDismissRequest = {},
        title = { Text("Separate every identity with isolated spaces") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                OnboardingPoint(
                    icon = { Icon(Icons.Default.Security, contentDescription = null) },
                    title = "Isolated Spaces",
                    description = "Each space has its own login sessions and app data.",
                )
                OnboardingPoint(
                    icon = { Icon(Icons.Default.Smartphone, contentDescription = null) },
                    title = "Original app is unaffected",
                    description = "Creating, using, or removing clones will not touch your original apps' data.",
                )
                OnboardingPoint(
                    icon = { Icon(Icons.Default.Apps, contentDescription = null) },
                    title = "Compatibility may vary",
                    description = "Some apps may have limited login, push, or system features; status is shown before adding.",
                )
            }
        },
        confirmButton = {
            TextButton(
                modifier = Modifier.testTag("complete-onboarding"),
                onClick = onContinue,
            ) {
                Text("Get Started")
            }
        },
    )
}

@Composable
private fun OnboardingPoint(
    icon: @Composable () -> Unit,
    title: String,
    description: String,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        icon()
        Column {
            Text(title, fontWeight = FontWeight.Bold)
            Text(
                description,
                modifier = Modifier.padding(top = 3.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
