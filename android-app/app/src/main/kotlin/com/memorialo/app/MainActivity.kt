package com.memorialo.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.memorialo.app.feature.auth.ForgotPasswordScreen
import com.memorialo.app.feature.auth.LoginScreen
import com.memorialo.app.feature.auth.RegisterScreen
import com.memorialo.app.feature.habit_detail.HabitDetailScreen
import com.memorialo.app.feature.habit_editor.HabitEditorScreen
import com.memorialo.app.feature.home.HomeScreen
import com.memorialo.app.feature.monetization.PaywallScreen
import com.memorialo.app.feature.settings.SettingsScreen
import com.memorialo.app.feature.stats.HabitStatsScreen
import com.memorialo.app.feature.timer.TimerScreen
import com.memorialo.app.ui.theme.MemorialoTheme

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as MemorialoApp).container
        setContent {
            MemorialoTheme {
                MemorialoNavHost(container)
            }
        }
    }
}

@Composable
private fun MemorialoNavHost(container: AppContainer) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                container = container,
                onCreateHabit = { navController.navigate("editor") },
                onOpenHabitDetail = { habitId -> navController.navigate("detail/$habitId") },
                onOpenHabitStats = { habitId -> navController.navigate("stats/$habitId") },
                onOpenTimer = { habitId -> navController.navigate("timer/$habitId") },
                onOpenSettings = { navController.navigate("settings") },
                onOpenPaywall = { navController.navigate("paywall") },
            )
        }
        composable("editor") {
            HabitEditorScreen(
                container = container,
                onSaved = { navController.popBackStack() },
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = "detail/{habitId}",
            arguments = listOf(navArgument("habitId") { type = NavType.StringType }),
        ) { backStack ->
            val habitId = backStack.arguments?.getString("habitId") ?: return@composable
            HabitDetailScreen(
                habitId = habitId,
                container = container,
                onOpenStats = { navController.navigate("stats/$habitId") },
                onOpenTimer = { navController.navigate("timer/$habitId") },
                onOpenPaywall = { navController.navigate("paywall") },
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = "stats/{habitId}",
            arguments = listOf(navArgument("habitId") { type = NavType.StringType }),
        ) { backStack ->
            val habitId = backStack.arguments?.getString("habitId") ?: return@composable
            HabitStatsScreen(
                habitId = habitId,
                container = container,
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = "timer/{habitId}",
            arguments = listOf(navArgument("habitId") { type = NavType.StringType }),
        ) { backStack ->
            val habitId = backStack.arguments?.getString("habitId") ?: return@composable
            TimerScreen(
                habitId = habitId,
                container = container,
                onSavedAndExit = { navController.popBackStack() },
            )
        }
        composable("settings") {
            SettingsScreen(
                container = container,
                onOpenRegister = { navController.navigate("register") },
                onOpenLogin = { navController.navigate("login") },
                onOpenPaywall = { navController.navigate("paywall") },
                onBack = { navController.popBackStack() },
            )
        }
        composable("register") {
            RegisterScreen(
                container = container,
                onAuthenticated = {
                    navController.popBackStack("home", inclusive = false)
                },
                onGoToLogin = { navController.navigate("login") },
                onBack = { navController.popBackStack() },
            )
        }
        composable("login") {
            LoginScreen(
                container = container,
                onAuthenticated = {
                    navController.popBackStack("home", inclusive = false)
                },
                onGoToRegister = { navController.navigate("register") },
                onGoToForgot = { navController.navigate("forgot") },
                onBack = { navController.popBackStack() },
            )
        }
        composable("forgot") {
            ForgotPasswordScreen(
                container = container,
                onDone = { navController.popBackStack() },
            )
        }
        composable("paywall") {
            PaywallScreen(
                container = container,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
