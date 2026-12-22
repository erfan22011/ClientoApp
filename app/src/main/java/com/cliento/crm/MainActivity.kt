package com.cliento.crm

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.cliento.crm.ui.ClientoAppRoot
import com.cliento.crm.ui.MainViewModel
import com.cliento.crm.ui.i18n.stringsFor
import com.cliento.crm.ui.security.AppLockManager

class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels {
        val container = (application as ClientoApplication).container
        MainViewModel.factory(container.repository, container.preferencesRepository)
    }

    private var isUnlocked by mutableStateOf(false)
    private var lockError by mutableStateOf<String?>(null)
    private var isAuthenticating by mutableStateOf(false)
    private var sharedSmsText by mutableStateOf<String?>(null)

    private fun extractSharedText(intent: Intent?): String? {
        return if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }
        } else null
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        extractSharedText(intent)?.let { sharedSmsText = it }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_IS_UNLOCKED, isUnlocked)
        outState.putBoolean(KEY_IS_AUTHENTICATING, isAuthenticating)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { !viewModel.preferencesLoaded.value }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState != null) {
            isUnlocked = savedInstanceState.getBoolean(KEY_IS_UNLOCKED, false)
            isAuthenticating = savedInstanceState.getBoolean(KEY_IS_AUTHENTICATING, false)
        } else {
            sharedSmsText = extractSharedText(intent)
        }

        lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP && !isAuthenticating && !isChangingConfigurations) {
                    if (viewModel.preferences.value.appLockEnabled) {
                        isUnlocked = false
                        lockError = null
                    }
                }
            }
        )

        setContent {
            val prefs by viewModel.preferences.collectAsState()
            val prefsLoaded by viewModel.preferencesLoaded.collectAsState()
            val strings = remember(prefs.language) { stringsFor(prefs.language) }
            val showLock = !prefsLoaded || (prefs.appLockEnabled && !isUnlocked)

            fun triggerAuth() {
                if (isAuthenticating || !prefsLoaded || !prefs.appLockEnabled) return
                if (!AppLockManager.canAuthenticate(this)) {
                    lockError = strings.appLockUnavailable
                    return
                }
                isAuthenticating = true
                lockError = null
                AppLockManager.authenticate(
                    activity = this,
                    title = strings.appLockTitle,
                    subtitle = strings.appLockPromptSubtitle,
                    onSuccess = {
                        isAuthenticating = false
                        isUnlocked = true
                        lockError = null
                    },
                    onError = { err ->
                        isAuthenticating = false
                        lockError = err
                    }
                )
            }

            LaunchedEffect(prefsLoaded, prefs.appLockEnabled, isUnlocked) {
                if (prefsLoaded && prefs.appLockEnabled && !isUnlocked) {
                    triggerAuth()
                }
            }

            ClientoAppRoot(
                viewModel = viewModel,
                isLocked = showLock,
                lockError = lockError,
                onUnlockClick = { triggerAuth() },
                sharedSmsText = sharedSmsText,
                onSharedTextConsumed = { sharedSmsText = null },
                onToggleAppLock = { enable ->
                    if (!enable) {
                        viewModel.setAppLockEnabled(false)
                        isUnlocked = true
                        lockError = null
                    } else if (isAuthenticating) {
                        return@ClientoAppRoot
                    } else if (!AppLockManager.canAuthenticate(this)) {
                        viewModel.emitMessage(strings.appLockUnavailable)
                    } else {
                        isAuthenticating = true
                        AppLockManager.authenticate(
                            activity = this,
                            title = strings.appLockTitle,
                            subtitle = strings.appLockPromptSubtitle,
                            onSuccess = {
                                isAuthenticating = false
                                isUnlocked = true
                                viewModel.setAppLockEnabled(true)
                                viewModel.emitMessage(strings.appLockEnabledMsg)
                            },
                            onError = { err ->
                                isAuthenticating = false
                                viewModel.emitMessage(err)
                            }
                        )
                    }
                }
            )
        }
    }

    companion object {
        private const val KEY_IS_UNLOCKED = "key_is_unlocked"
        private const val KEY_IS_AUTHENTICATING = "key_is_authenticating"
    }
}
