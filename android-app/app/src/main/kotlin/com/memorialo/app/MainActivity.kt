package com.memorialo.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.memorialo.app.domain.AppThemeStyle
import com.memorialo.app.feature.auth.ForgotPasswordScreen
import com.memorialo.app.feature.auth.LoginScreen
import com.memorialo.app.feature.auth.RegisterScreen
import com.memorialo.app.feature.habit_detail.HabitDetailScreen
import com.memorialo.app.feature.habit_editor.HabitEditorScreen
import com.memorialo.app.feature.home.HomeScreen
import com.memorialo.app.feature.monetization.PaywallScreen
import com.memorialo.app.feature.onboarding.OnboardingScreen
import com.memorialo.app.feature.settings.ArchivedHabitsScreen
import com.memorialo.app.feature.settings.SettingsScreen
import com.memorialo.app.feature.stats.HabitStatsScreen
import com.memorialo.app.feature.timer.TimerScreen
import com.memorialo.app.ui.theme.MemorialoTheme

class MainActivity : AppCompatActivity() {
    companion object {
        const val EXTRA_OPEN_HABIT_ID = "extra_open_habit_id"
        const val EXTRA_OPEN_HABIT_DATE = "extra_open_habit_date"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as MemorialoApp).container
        val openHabitId = intent?.getStringExtra(EXTRA_OPEN_HABIT_ID)
        val openHabitDate = intent?.getStringExtra(EXTRA_OPEN_HABIT_DATE)
        setContent {
            val appState by container.repository.observeAppState().collectAsStateWithLifecycle(initialValue = null)
            val state = appState
            MemorialoTheme(themeStyle = state?.themeStyle ?: AppThemeStyle.CLASSIC) {
                if (state == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                    )
                } else {
                    MemorialoNavHost(
                        container = container,
                        startDestination = if (state.onboardingCompleted) "home" else "onboarding",
                        initialHabitId = openHabitId,
                        initialHabitDate = openHabitDate,
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Composable
private fun MemorialoNavHost(
    container: AppContainer,
    startDestination: String,
    initialHabitId: String? = null,
    initialHabitDate: String? = null,
) {
    val navController = rememberNavController()

    LaunchedEffect(initialHabitId, initialHabitDate) {
        if (!initialHabitId.isNullOrBlank()) {
            val route = if (!initialHabitDate.isNullOrBlank()) {
                "detail/$initialHabitId?date=$initialHabitDate"
            } else {
                "detail/$initialHabitId"
            }
            navController.navigate(route)
        }
    }

    NavHost(navController = navController, startDestination = startDestination) {
        composable("onboarding") {
            OnboardingScreen(
                container = container,
                onFinished = {
                    navController.navigate("home") {
                        popUpTo("onboarding") { inclusive = true }
                    }
                },
            )
        }
        composable("home") {
            HomeScreen(
                container = container,
                onCreateHabit = { navController.navigate("editor") },
                onOpenHabitDetail = { habitId, dateIso ->
                    navController.navigate("detail/$habitId?date=$dateIso")
                },
                onOpenRegister = { navController.navigate("register") },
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
            route = "editor/{habitId}",
            arguments = listOf(navArgument("habitId") { type = NavType.StringType }),
        ) { backStack ->
            val habitId = backStack.arguments?.getString("habitId") ?: return@composable
            HabitEditorScreen(
                container = container,
                editHabitId = habitId,
                onSaved = { navController.popBackStack() },
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = "detail/{habitId}?date={date}",
            arguments = listOf(
                navArgument("habitId") { type = NavType.StringType },
                navArgument("date") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { backStack ->
            val habitId = backStack.arguments?.getString("habitId") ?: return@composable
            val dateIso = backStack.arguments?.getString("date")
            HabitDetailScreen(
                habitId = habitId,
                selectedDateIso = dateIso,
                container = container,
                onEditHabit = { navController.navigate("editor/$habitId") },
                onArchived = { navController.popBackStack() },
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
                onOpenOnboarding = { navController.navigate("onboarding") },
                onOpenArchivedHistory = { navController.navigate("archived_history") },
                onAccountDeleted = {
                    navController.navigate("onboarding") {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onBack = { navController.popBackStack() },
            )
        }
        composable("archived_history") {
            ArchivedHabitsScreen(
                container = container,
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
