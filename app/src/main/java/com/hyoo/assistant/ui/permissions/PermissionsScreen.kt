package com.hyoo.assistant.ui.permissions

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hyoo.assistant.AppContainer
import com.hyoo.assistant.R
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.system.PermissionStatus
import com.hyoo.assistant.ui.AssistantViewModel
import com.hyoo.assistant.ui.components.PermissionRow
import com.hyoo.assistant.ui.theme.HyooMuted

@Composable
fun PermissionsScreen(
    container: AppContainer,
    viewModel: AssistantViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pending by remember { mutableStateOf<Capability?>(null) }

    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        pending = null
        viewModel.refreshPermissions()
    }
    val runtimeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        pending = null
        viewModel.refreshPermissions()
    }

    fun request(capability: Capability) {
        val runtime = container.permissions.runtimePermission(capability)
        if (runtime != null) {
            pending = capability
            runtimeLauncher.launch(runtime)
            return
        }
        val intent = container.permissions.settingsIntent(capability)
        if (intent != null) {
            pending = capability
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            settingsLauncher.launch(intent)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Text(
                text = stringResource(R.string.permissions),
                style = MaterialTheme.typography.headlineSmall,
            )
        }
        Text(
            text = stringResource(R.string.permissions_intro),
            style = MaterialTheme.typography.bodySmall,
            color = HyooMuted,
        )
        Spacer(Modifier.height(12.dp))
        val statuses = state.statuses
        statuses.forEach { status ->
            PermissionBlock(
                status = status,
                highlighted = pending == status.capability,
                onGrant = { request(status.capability) },
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PermissionBlock(
    status: PermissionStatus,
    highlighted: Boolean,
    onGrant: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
        },
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            PermissionRow(status = status, onGrant = onGrant)
            if (status.capability == Capability.DEFAULT_ASSISTANT) {
                Text(
                    text = stringResource(R.string.default_assistant_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = HyooMuted,
                )
            }
            if (status.capability == Capability.SYSTEM_ALERT_WINDOW) {
                Text(
                    text = stringResource(R.string.floating_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = HyooMuted,
                )
            }
            if (status.capability == Capability.NOTIFICATION_LISTENER) {
                Text(
                    text = stringResource(R.string.notification_access_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = HyooMuted,
                )
            }
            if (status.capability == Capability.ACCESSIBILITY) {
                Text(
                    text = stringResource(R.string.accessibility_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = HyooMuted,
                )
            }
        }
    }
}
