package com.hyoo.assistant.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hyoo.assistant.AppContainer
import com.hyoo.assistant.R
import com.hyoo.assistant.domain.model.CommandCategory
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.SafetyLevel
import com.hyoo.assistant.ui.AssistUiState
import com.hyoo.assistant.ui.components.CommandRow
import com.hyoo.assistant.ui.components.EmptyMessage
import com.hyoo.assistant.ui.components.HyooTextField
import com.hyoo.assistant.ui.components.PrimaryButton
import com.hyoo.assistant.ui.theme.HyooMuted
import com.hyoo.assistant.ui.theme.HyooTeal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommandLibraryScreen(
    state: AssistUiState,
    container: AppContainer,
    onRun: (CommandSpec) -> Unit,
    onFavorite: (CommandSpec) -> Unit,
    onAddPhrase: (String, CommandSpec) -> Unit,
) {
    val lang = state.lang
    var query by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<CommandSpec?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val all = container.registry.commands
    val filtered = remember(query, categoryId, state.favorites) {
        val base = if (categoryId == null) {
            container.registry.commands
        } else {
            container.registry.commands.filter { it.category.id == categoryId }
        }
        val searched = if (query.isBlank()) base else base.filter { spec ->
            spec.title.get(lang).contains(query, ignoreCase = true) ||
                spec.title.fa.contains(query) ||
                spec.title.en.contains(query, ignoreCase = true) ||
                spec.id.contains(query.lowercase()) ||
                spec.examples.any { it.fa.contains(query) || it.en.contains(query, ignoreCase = true) }
        }
        searched.sortedWith(
            compareByDescending<CommandSpec> { it.id in state.favorites }
                .thenBy { it.category.ordinal },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text(
                text = stringResource(R.string.command_library),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.commands_supported, all.size),
                style = MaterialTheme.typography.bodySmall,
                color = HyooMuted,
            )
            Spacer(Modifier.height(10.dp))
            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(stringResource(R.string.search_commands), style = MaterialTheme.typography.bodyMedium)
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = HyooMuted)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = HyooMuted)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(50),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = HyooTeal,
                ),
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    CategoryChip(
                        label = stringResource(R.string.all_categories),
                        selected = categoryId == null,
                        onClick = { categoryId = null },
                    )
                }
                items(container.registry.categoriesInUse()) { category ->
                    CategoryChip(
                        label = category.title.get(lang),
                        selected = categoryId == category.id,
                        onClick = {
                            categoryId = if (categoryId == category.id) null else category.id
                        },
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            EmptyMessage(stringResource(R.string.no_results), modifier = Modifier.padding(horizontal = 20.dp))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 4.dp,
                    bottom = 24.dp,
                ),
            ) {
                items(filtered, key = { it.id }) { spec ->
                    CommandRow(
                        spec = spec,
                        lang = lang,
                        favorite = spec.id in state.favorites,
                        onFavorite = { onFavorite(spec) },
                        onClick = { selected = spec },
                    )
                }
            }
        }
    }

    selected?.let { spec ->
        ModalBottomSheet(
            onDismissRequest = { selected = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            CommandDetail(
                spec = spec,
                state = state,
                onRun = {
                    selected = null
                    onRun(spec)
                },
                onFavorite = { onFavorite(spec) },
                onAddPhrase = { phrase -> onAddPhrase(phrase, spec) },
            )
        }
    }
}

@Composable
private fun CategoryChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        color = if (selected) HyooTeal.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) HyooTeal.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) HyooTeal else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CommandDetail(
    spec: CommandSpec,
    state: AssistUiState,
    onRun: () -> Unit,
    onFavorite: () -> Unit,
    onAddPhrase: (String) -> Unit,
) {
    val lang = state.lang
    var phrase by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(spec.title.get(lang), style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SafetyBadge(spec.safety)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(50),
            ) {
                Text(
                    text = spec.category.title.get(lang),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = stringResource(R.string.examples),
            style = MaterialTheme.typography.titleSmall,
            color = HyooMuted,
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            spec.examples.take(3).forEach { example ->
                val text = example.get(lang)
                if (text.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "«$text»",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton(stringResource(R.string.run), onClick = onRun)
            androidx.compose.material3.TextButton(onClick = onFavorite) {
                Text(
                    text = stringResource(
                        if (spec.id in state.favorites) R.string.remove_from_favorites else R.string.add_to_favorites,
                    ),
                    color = HyooTeal,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        Text(
            text = stringResource(R.string.custom_phrase),
            style = MaterialTheme.typography.titleSmall,
            color = HyooMuted,
        )
        HyooTextField(
            value = phrase,
            onValueChange = { phrase = it },
            placeholder = stringResource(R.string.phrase_hint),
            onSend = {
                if (phrase.isNotBlank()) {
                    onAddPhrase(phrase)
                    phrase = ""
                }
            },
        )
        Text(
            text = "id: ${spec.id}",
            style = MaterialTheme.typography.labelSmall,
            color = HyooMuted,
        )
    }
}

@Composable
private fun SafetyBadge(safety: SafetyLevel) {
    val (labelRes, color) = when (safety) {
        SafetyLevel.SAFE -> R.string.safety_safe to HyooTeal
        SafetyLevel.CONFIRM -> R.string.safety_confirm to MaterialTheme.colorScheme.tertiary
        SafetyLevel.RESTRICTED -> R.string.safety_restricted to MaterialTheme.colorScheme.error
    }
    Surface(color = color.copy(alpha = 0.14f), shape = RoundedCornerShape(50)) {
        Text(
            text = stringResource(labelRes),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}
