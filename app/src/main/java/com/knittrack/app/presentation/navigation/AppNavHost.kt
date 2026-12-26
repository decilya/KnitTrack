package com.knittrack.app.presentation.navigation

import com.knittrack.app.presentation.feature_card.CraftCardScreen
import com.knittrack.app.presentation.feature_projects.ProjectsDestination
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.knittrack.app.presentation.feature_add_project.AddProjectScreen
import com.knittrack.app.presentation.feature_pattern_editor.PatternEditorScreen
import com.knittrack.app.presentation.feature_projects.ProjectsListScreen
import com.knittrack.app.presentation.feature_settings.SettingsScreen
import com.knittrack.app.presentation.feature_stats.StatsScreen
import com.knittrack.app.presentation.feature_timer.TimerScreen

/** Граф навигации приложения. */
@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    
    NavHost(
        navController = navController,
        startDestination = Screen.ProjectsList.route
    ) {
        composable(Screen.ProjectsList.route) {
            ProjectsListScreen(onNavigate = { navController.navigate(it.route()) })
        }

        composable(
            route = "${Screen.EditProject.route}/{projectId}",
            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
        ) {
            AddProjectScreen(
                onNavigateBack = { navController.popBackStack() },
                onProjectSaved = { navController.popBackStack() },
                onFillCard = { projectId ->
                    navController.navigate("${Screen.CraftCard.route}/$projectId") {
                        popUpTo(Screen.ProjectsList.route)
                    }
                }
            )
        }

        composable(Screen.AddProject.route) {
            AddProjectScreen(
                onNavigateBack = { navController.popBackStack() },
                onProjectSaved = { navController.popBackStack() },
                onFillCard = { projectId ->
                    navController.navigate("${Screen.CraftCard.route}/$projectId") {
                        popUpTo(Screen.ProjectsList.route)
                    }
                }
            )
        }
        
        composable(
            route = "${Screen.CraftCard.route}/{projectId}",
            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
        ) {
            CraftCardScreen(onClose = { navController.popBackStack() })
        }

        composable(
            route = "${Screen.Timer.route}/{projectId}",
            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
        ) {
            TimerScreen(
                onNavigateToProjects = { navController.popBackStack() },
                onNavigateToPatternEditor = { patternId ->
                    navController.navigate("${Screen.PatternEditor.route}/$patternId")
                },
                onNavigateToCard = { projectId -> navController.navigate("${Screen.CraftCard.route}/$projectId") }
            )
        }

        composable(
            route = "${Screen.Stats.route}/{projectId}",
            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
        ) {
            StatsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.PatternEditorNew.route) {
            PatternEditorScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = "${Screen.PatternEditor.route}/{patternId}",
            arguments = listOf(navArgument("patternId") { type = NavType.LongType })
        ) {
            PatternEditorScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}

private fun ProjectsDestination.route(): String = when (this) {
    ProjectsDestination.NewProject -> Screen.AddProject.route
    ProjectsDestination.Patterns -> Screen.PatternEditorNew.route
    ProjectsDestination.Settings -> Screen.Settings.route
    is ProjectsDestination.Counter -> "${Screen.Timer.route}/$projectId"
    is ProjectsDestination.Stats -> "${Screen.Stats.route}/$projectId"
    is ProjectsDestination.Card -> "${Screen.CraftCard.route}/$projectId"
    is ProjectsDestination.EditProject -> "${Screen.EditProject.route}/$projectId"
    is ProjectsDestination.PatternEditor -> "${Screen.PatternEditor.route}/$patternId"
}
