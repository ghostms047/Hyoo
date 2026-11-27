package com.hyoo.assistant.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hyoo.assistant.AppContainer
import com.hyoo.assistant.HyooApp
import com.hyoo.assistant.R
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.ui.home.HomeScreen
import com.hyoo.assistant.ui.library.CommandLibraryScreen
import com.hyoo.assistant.ui.permissions.PermissionsScreen
import com.hyoo.assistant.ui.privacy.PrivacyScreen
import com.hyoo.assistant.ui.routines.RoutinesScreen
import com.hyoo.assistant.ui.settings.SettingsScreen
import com.hyoo.assistant.ui.theme.HyooTeal
import com.hyoo.assistant.ui.theme.HyooTheme

class MainActivity : ComponentActivity() {

    private val container: AppContainer by lazy { (application as HyooApp).container }
    private val viewModel: AssistantViewModel by viewModels { AssistantViewModel.factory(container) }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        val initialScreen = intent?.getStringExtra("screen")
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            HyooTheme(state.settings) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides
                        if (state.lang == Lang.FA) LayoutDirection.Rtl else LayoutDirection.Ltr,
                ) {
                    HyooRoot(
                        viewModel = viewModel,
                        container = container,
                        initialScreen = initialScreen,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
    }
}

enum class HyooScreen(val route: String) {
    HOME("home"),
    LIBRARY("library"),
    ROUTINES("routines"),
    SETTINGS("settings"),
    PERMISSIONS("permissions"),
    PRIVACY("privacy");

    companion object {
        fun from(route: String?): HyooScreen =
            entries.firstOrNull { it.route == route } ?: HOME
    }
}

@Composable
fun HyooRoot(
    viewModel: AssistantViewModel,
    container: AppContainer,
    initialScreen: String? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val routines by container.routineRepository.observe()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var screen by rememberSaveable { mutableStateOf(HyooScreen.from(initialScreen)) }

    val quickActions = remember {
        listOfNotNull(
            "device.flashlight.on",
            "device.wifi.off",
            "timer.quick.10",
            "info.battery.percent",
        ).mapNotNull { container.registry.get(it) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (screen in setOf(HyooScreen.HOME, HyooScreen.LIBRARY, HyooScreen.ROUTINES, HyooScreen.SETTINGS)) {
                HyooBottomBar(screen) { screen = it }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
        ) {
            when (screen) {
                HyooScreen.HOME -> HomeScreen(
                    state = state,
                    quickActions = quickActions,
                    onMic = viewModel::toggleMic,
                    onSubmit = viewModel::submit,
                    onSuggestion = viewModel::runSpec,
                    onConfirm = viewModel::confirmPending,
                    onCancel = viewModel::cancelPending,
                    onChoose = viewModel::choose,
                    commandCount = container.registry.size,
                    onOpenPermission = { screen = HyooScreen.PERMISSIONS },
                    onOpenLibrary = { screen = HyooScreen.LIBRARY },
                    onOpenPermissions = { screen = HyooScreen.PERMISSIONS },
                    onOpenSettings = { screen = HyooScreen.SETTINGS },
                )
                HyooScreen.LIBRARY -> CommandLibraryScreen(
                    state = state,
                    container = container,
                    onRun = { spec ->
                        viewModel.runSpec(spec)
                        screen = HyooScreen.HOME
                    },
                    onFavorite = viewModel::toggleFavorite,
                    onAddPhrase = viewModel::addCustomPhrase,
                )
                HyooScreen.ROUTINES -> RoutinesScreen(
                    state = state,
                    routines = routines,
                    container = container,
                    onRun = { routine ->
                        viewModel.runRoutine(routine)
                        screen = HyooScreen.HOME
                    },
                    onCreate = viewModel::createRoutine,
                    onAddStep = viewModel::addRoutineStep,
                    onRemoveStep = viewModel::removeRoutineStep,
                    onMoveStep = viewModel::moveRoutineStep,
                    onToggleStep = viewModel::toggleRoutineStep,
                    onSetEnabled = viewModel::setRoutineEnabled,
                    onDelete = viewModel::deleteRoutine,
                )
                HyooScreen.SETTINGS -> SettingsScreen(
                    state = state,
                    container = container,
                    viewModel = viewModel,
                    onOpenPermissions = { screen = HyooScreen.PERMISSIONS },
                    onOpenPrivacy = { screen = HyooScreen.PRIVACY },
                )
                HyooScreen.PERMISSIONS -> PermissionsScreen(
                    container = container,
                    viewModel = viewModel,
                    onBack = { screen = HyooScreen.SETTINGS },
                )
                HyooScreen.PRIVACY -> PrivacyScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { screen = HyooScreen.SETTINGS },
                    onOpenPermissions = { screen = HyooScreen.PERMISSIONS },
                )
            }
        }
    }
}

@Composable
private fun HyooBottomBar(current: HyooScreen, onSelect: (HyooScreen) -> Unit) {
    Row(
        modifier = Modifier
            .navigationBarsPadding()
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BottomItem(
            icon = Icons.Rounded.Home,
            label = stringResource(R.string.home),
            selected = current == HyooScreen.HOME,
            onClick = { onSelect(HyooScreen.HOME) },
        )
        BottomItem(
            icon = Icons.Rounded.GridView,
            label = stringResource(R.string.command_library),
            selected = current == HyooScreen.LIBRARY,
            onClick = { onSelect(HyooScreen.LIBRARY) },
        )
        BottomItem(
            icon = Icons.Rounded.AutoAwesome,
            label = stringResource(R.string.routines),
            selected = current == HyooScreen.ROUTINES,
            onClick = { onSelect(HyooScreen.ROUTINES) },
        )
        BottomItem(
            icon = Icons.Rounded.Settings,
            label = stringResource(R.string.settings),
            selected = current == HyooScreen.SETTINGS,
            onClick = { onSelect(HyooScreen.SETTINGS) },
        )
    }
}

@Composable
private fun BottomItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) HyooTeal else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) HyooTeal else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
