package com.example

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.OvertimeRepository
import com.example.data.PreferencesRepository
import com.example.data.authStateFlow
import com.example.data.signOutUser
import com.example.model.AppThemeMode
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MainWorkspaceRoot
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.CatatLemburTheme
import com.example.viewmodel.CatatLemburViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CatatLemburApp()
        }
    }
}

@Composable
private fun CatatLemburApp() {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val preferencesRepository = remember(context) {
        PreferencesRepository(context.applicationContext)
    }
    val credentialManager = remember(context) {
        CredentialManager.create(context)
    }

    val themeMode by preferencesRepository.themeMode.collectAsStateWithLifecycle(
        initialValue = AppThemeMode.SYSTEM
    )
    val systemDark = isSystemInDarkTheme()
    val isDarkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    var showSplash by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(2200L)
        showSplash = false
    }

    val currentUser by remember { Firebase.auth.authStateFlow() }.collectAsStateWithLifecycle(
        initialValue = Firebase.auth.currentUser
    )

    CatatLemburTheme(darkTheme = isDarkTheme) {
        val bgArgb = MaterialTheme.colorScheme.background.toArgb()
        SideEffect {
            val activity = context as? Activity
            activity?.window?.setBackgroundDrawable(ColorDrawable(bgArgb))
            view.rootView.setBackgroundColor(bgArgb)
        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Crossfade(
                targetState = showSplash,
                animationSpec = tween(durationMillis = 450),
                label = "splash_transition"
            ) { splashVisible ->
                if (splashVisible) {
                    SplashScreen()
                } else {
                    val user = currentUser
                    if (user == null) {
                        AuthScreen(
                            isDarkTheme = isDarkTheme,
                            onToggleTheme = {
                                scope.launch {
                                    val next = if (isDarkTheme) AppThemeMode.LIGHT else AppThemeMode.DARK
                                    preferencesRepository.setThemeMode(next)
                                }
                            },
                            onAuthSuccess = {
                                // AuthStateListener updates currentUser reactively
                            }
                        )
                    } else {
                        val uid = user.uid
                        val displayName = user.displayName?.takeIf { it.isNotBlank() }
                            ?: user.email?.substringBefore("@")
                            ?: "Pengguna"

                        key(uid) {
                            val vm: CatatLemburViewModel = viewModel(
                                key = uid,
                                factory = viewModelFactory {
                                    initializer {
                                        val app = checkNotNull(this[APPLICATION_KEY]) {
                                            "APPLICATION_KEY missing from CreationExtras"
                                        }
                                        val databaseId = app.getString(R.string.firestore_database_id)
                                        val db = FirebaseFirestore.getInstance(databaseId)
                                        CatatLemburViewModel(
                                            repository = OvertimeRepository(db),
                                            preferences = PreferencesRepository(app.applicationContext),
                                            currentUserId = uid,
                                            currentUserDisplayName = displayName
                                        )
                                    }
                                }
                            )

                            MainWorkspaceRoot(
                                viewModel = vm,
                                isDarkTheme = isDarkTheme,
                                onSignOut = {
                                    signOutUser(
                                        credentialManager = credentialManager,
                                        scope = scope
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
