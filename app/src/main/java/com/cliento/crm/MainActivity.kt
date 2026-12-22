package com.cliento.crm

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
import com.cliento.crm.ui.ClientoAppRoot
import com.cliento.crm.ui.MainViewModel
import com.cliento.crm.ui.i18n.stringsFor
import com.cliento.crm.ui.security.AppLockManager

class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels {
        val container = (application as ClientoApplication).container
        MainViewModel.factory(container.repository, container.preferencesRepository)
    }

    private var lockError by mutableStateOf<String?>(null)
    private var isAuthenticating = false
    private var autoPromptShown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { !viewModel.preferencesLoaded.value }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val prefs by viewModel.preferences.collectAsState()
            val prefsLoaded by viewModel.preferencesLoaded.collectAsState()
            val isUnlocked by viewModel.isSessionUnlocked.collectAsState()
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
                        lockError = null
                        viewModel.markSessionUnlocked()
                    },
                    onError = { err ->
                        isAuthenticating = false
                        lockError = err
                    }
                )
            }

            // Prompt automatically once per cold launch when app lock is enabled.
            // Pressing Home / switching apps keeps the session unlocked until the app is closed.
            LaunchedEffect(prefsLoaded, prefs.appLockEnabled, isUnlocked) {
                if (prefsLoaded && prefs.appLockEnabled && !isUnlocked && !autoPromptShown) {
                    autoPromptShown = true
                    triggerAuth()
                }
            }

            ClientoAppRoot(
                viewModel = viewModel,
                isLocked = showLock,
                lockError = lockError,
                onUnlockClick = {
                    // Always allow manual retry from the Unlock button.
                    isAuthenticating = false
                    triggerAuth()
                },
                onToggleAppLock = { enable ->
                    if (!enable) {
                        viewModel.setAppLockEnabled(false)
                        viewModel.markSessionUnlocked()
                        lockError = null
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
                                viewModel.markSessionUnlocked()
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
}
