package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutGoogle
import com.example.ui.MainViewModel
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ContactScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.PrivacyScreen
import com.example.ui.screens.TermsScreen
import com.example.ui.theme.PRSmartbotTheme

const val ROUTE_CHAT = "chat"
const val ROUTE_LOGIN = "login"
const val ROUTE_HISTORY = "history"
const val ROUTE_PRIVACY = "privacy"
const val ROUTE_TERMS = "terms"
const val ROUTE_CONTACT = "contact"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val navController = rememberNavController()
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val credentialManager = remember { CredentialManager.create(context) }

            // Silent auto sign-in for returning Google users (never blocks guest usage)
            LaunchedEffect(Unit) {
                attemptAutoSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    scope = scope,
                    onAuthSuccess = { viewModel.onSignedInComplete() },
                    onUnauthenticated = {}
                )
            }

            PRSmartbotTheme(darkTheme = state.darkTheme) {
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_CHAT
                ) {
                    composable(ROUTE_CHAT) {
                        ChatScreen(
                            viewModel = viewModel,
                            onNavigateLogin = { navController.navigate(ROUTE_LOGIN) },
                            onNavigateHistory = { navController.navigate(ROUTE_HISTORY) },
                            onNavigatePrivacy = { navController.navigate(ROUTE_PRIVACY) },
                            onNavigateTerms = { navController.navigate(ROUTE_TERMS) },
                            onNavigateContact = { navController.navigate(ROUTE_CONTACT) },
                            onSignOut = {
                                signOutGoogle(credentialManager, scope) {
                                    viewModel.onSignedOutComplete()
                                }
                            }
                        )
                    }
                    composable(ROUTE_LOGIN) {
                        LoginScreen(
                            onBack = { navController.popBackStack() },
                            onAuthSuccess = {
                                viewModel.onSignedInComplete()
                                navController.popBackStack()
                            }
                        )
                    }
                    composable(ROUTE_HISTORY) {
                        HistoryScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onNavigateLogin = { navController.navigate(ROUTE_LOGIN) }
                        )
                    }
                    composable(ROUTE_PRIVACY) {
                        PrivacyScreen(onBack = { navController.popBackStack() })
                    }
                    composable(ROUTE_TERMS) {
                        TermsScreen(onBack = { navController.popBackStack() })
                    }
                    composable(ROUTE_CONTACT) {
                        ContactScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
