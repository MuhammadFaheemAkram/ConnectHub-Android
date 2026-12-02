package co.bitfuse.connecthub.core.navigation

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import co.bitfuse.connecthub.feature.auth.SessionViewModel
import co.bitfuse.connecthub.feature.auth.SplashRoute

@Composable
fun ConnectHubNavHost(
    modifier: Modifier = Modifier,
) {
    val rootNavController = rememberNavController()
    val sessionViewModel: SessionViewModel = hiltViewModel()
    val isLoggedIn by sessionViewModel.isLoggedIn.collectAsStateWithLifecycle()

    // Step 8A, the session gate: the session ended without the user asking
    // (the refresh token expired or was revoked, the account was suspended).
    // Back to login from anywhere in the main graph.
    LaunchedEffect(isLoggedIn) {
        val inMainGraph = rootNavController.currentBackStackEntry?.destination?.route == RootRoute.MainGraph.route
        if (isLoggedIn == false && inMainGraph) {
            rootNavController.navigate(RootRoute.AuthGraph.route) {
                popUpTo(RootRoute.MainGraph.route) { inclusive = true }
            }
        }
    }

    NavHost(
        navController = rootNavController,
        startDestination = RootRoute.Splash.route,
        modifier = modifier,
    ) {
        composable(RootRoute.Splash.route) {
            SplashRoute(
                onAuthenticated = {
                    rootNavController.navigate(RootRoute.MainGraph.route) {
                        popUpTo(RootRoute.Splash.route) {
                            inclusive = true
                        }
                    }
                },
                onUnauthenticated = {
                    rootNavController.navigate(RootRoute.AuthGraph.route) {
                        popUpTo(RootRoute.Splash.route) {
                            inclusive = true
                        }
                    }
                },
            )
        }
        authGraph(rootNavController)
        composable(RootRoute.MainGraph.route) {
            ConnectHubMainScaffold(
                onLogout = {
                    sessionViewModel.logout()
                    rootNavController.navigate(RootRoute.AuthGraph.route) {
                        popUpTo(RootRoute.MainGraph.route) {
                            inclusive = true
                        }
                    }
                },
            )
        }
    }
}
