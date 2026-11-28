package com.hyoo.assistant.ui.assist

import android.Manifest
import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hyoo.assistant.AppContainer
import com.hyoo.assistant.HyooApp
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.service.AssistLauncher
import com.hyoo.assistant.ui.AssistantViewModel
import com.hyoo.assistant.ui.AssistStage
import com.hyoo.assistant.ui.theme.HyooTheme
import kotlinx.coroutines.delay

/**
 * Translucent, floating entry point. Works over any app and (where Android
 * allows) from the lock screen. Commands that need authentication go through
 * the system keyguard, never around it.
 */
class AssistActivity : ComponentActivity() {

    private val container: AppContainer by lazy { (application as HyooApp).container }
    private val viewModel: AssistantViewModel by viewModels { AssistantViewModel.factory(container) }

    private val micLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.refreshPermissions()
        if (granted) {
            viewModel.startListening()
        } else {
            viewModel.dismissResult()
        }
    }

    private val runtimeLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshPermissions()
    }

    private val specialLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.refreshPermissions()
    }

    private val deleteLauncher = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        viewModel.clearDeleteToken()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            HyooTheme(state.settings) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides
                        if (state.lang == Lang.FA) LayoutDirection.Rtl else LayoutDirection.Ltr,
                ) {
                    AssistPanel(
                        state = state,
                        onSubmit = viewModel::submit,
                        onMic = viewModel::toggleMic,
                        onConfirm = { confirmWithAuthentication() },
                        onCancel = viewModel::cancelPending,
                        onChoose = viewModel::choose,
                        onRunSpec = viewModel::runSpec,
                        onOpenPermission = { capability -> openCapability(capability) },
                        onClose = { finish() },
                    )

                    LaunchedEffect(Unit) {
                        val text = intent?.getStringExtra(AssistLauncher.EXTRA_TEXT)
                        val autoListen = intent?.getBooleanExtra(AssistLauncher.EXTRA_AUTO_LISTEN, true) ?: true
                        viewModel.refreshPermissions()
                        if (!text.isNullOrBlank()) {
                            viewModel.submit(text)
                        } else if (autoListen) {
                            listenWithPermission()
                        }
                    }

                    LaunchedEffect(state.stage, state.speaking) {
                        val stage = state.stage
                        if (stage is AssistStage.Responding &&
                            stage.success &&
                            stage.autoDismiss &&
                            state.settings.autoDismiss &&
                            !state.speaking
                        ) {
                            delay(1600)
                            finish()
                        }
                    }

                    LaunchedEffect(state.pendingDeleteToken) {
                        val token = state.pendingDeleteToken
                        if (token != null) {
                            val sender = viewModel.prepareDeleteSender(token)
                            if (sender != null) {
                                deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                            } else {
                                viewModel.clearDeleteToken()
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val text = intent.getStringExtra(AssistLauncher.EXTRA_TEXT)
        if (!text.isNullOrBlank()) {
            viewModel.submit(text)
        } else if (intent.getBooleanExtra(AssistLauncher.EXTRA_AUTO_LISTEN, true)) {
            listenWithPermission()
        }
    }

    private fun listenWithPermission() {
        if (container.permissions.has(Capability.MICROPHONE)) {
            viewModel.startListening()
        } else {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun openCapability(capability: Capability) {
        val runtime = container.permissions.runtimePermission(capability)
        if (runtime != null) {
            runtimeLauncher.launch(runtime)
            return
        }
        container.permissions.settingsIntent(capability)?.let { specialLauncher.launch(it) }
    }

    private fun confirmWithAuthentication() {
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard?.isKeyguardLocked == true) {
            keyguard.requestDismissKeyguard(
                this,
                object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() = viewModel.confirmPending()
                    override fun onDismissCancelled() = viewModel.cancelPending()
                    override fun onDismissError() = viewModel.cancelPending()
                },
            )
        } else {
            viewModel.confirmPending()
        }
    }

    override fun onDestroy() {
        viewModel.stopListening()
        super.onDestroy()
    }
}
