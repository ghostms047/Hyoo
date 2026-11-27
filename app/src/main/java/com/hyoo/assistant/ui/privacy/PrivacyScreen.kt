package com.hyoo.assistant.ui.privacy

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hyoo.assistant.R
import com.hyoo.assistant.ui.AssistantViewModel
import com.hyoo.assistant.ui.AssistUiState
import com.hyoo.assistant.ui.components.PrimaryButton
import com.hyoo.assistant.ui.components.SettingSwitch
import com.hyoo.assistant.ui.components.SecondaryButton
import com.hyoo.assistant.ui.theme.HyooMuted

@Composable
fun PrivacyScreen(
    state: AssistUiState,
    viewModel: AssistantViewModel,
    onBack: () -> Unit,
    onOpenPermissions: () -> Unit,
) {
    val current by viewModel.state.collectAsStateWithLifecycle()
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
                text = stringResource(R.string.privacy),
                style = MaterialTheme.typography.headlineSmall,
            )
        }
        Text(
            text = stringResource(R.string.privacy_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(10.dp))
        PrivacyPoint(stringResource(R.string.privacy_mic))
        PrivacyPoint(stringResource(R.string.privacy_history))
        PrivacyPoint(stringResource(R.string.history_hint))
        Spacer(Modifier.height(12.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                SettingSwitch(
                    title = stringResource(R.string.history_setting),
                    subtitle = stringResource(R.string.history_hint),
                    checked = current.settings.historyEnabled,
                    onCheckedChange = viewModel::setHistoryEnabled,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton(stringResource(R.string.clear_history)) {
                        viewModel.clearHistory()
                    }
                    SecondaryButton(stringResource(R.string.delete_all_data)) {
                        viewModel.deleteAllData()
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.privacy_permissions),
            style = MaterialTheme.typography.bodySmall,
            color = HyooMuted,
        )
        Spacer(Modifier.height(6.dp))
        PrimaryButton(stringResource(R.string.review_permissions), onClick = onOpenPermissions)
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun PrivacyPoint(text: String) {
    Row(modifier = Modifier.padding(vertical = 4.dp)) {
        Text("•  ", color = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodySmall, color = HyooMuted)
    }
}
