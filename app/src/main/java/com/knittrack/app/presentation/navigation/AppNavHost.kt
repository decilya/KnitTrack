package com.knittrack.app.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.knittrack.app.presentation.feature_add_project.AddProjectScreen
import com.knittrack.app.presentation.feature_card.CraftCardScreen
import com.knittrack.app.presentation.feature_pattern_editor.PatternEditorScreen
import com.knittrack.app.presentation.feature_projects.ProjectsDestination
import com.knittrack.app.presentation.feature_projects.ProjectsListScreen
import com.knittrack.app.presentation.feature_settings.SettingsScreen
import com.knittrack.app.presentation.feature_stats.StatsScreen
import com.knittrack.app.presentation.feature_timer.TimerScreen

/** Граф навигации приложения. */
@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    val goBack: () -> Unit = { navController.popBackStack() }

    NavHost(navController = navController, startDestination = Screen.ProjectsList.route) {
        composable(Screen.ProjectsList.route) {
            ProjectsListScreen(onNavigate = { navController.navigate(it.route()) })
        }
        composable(Screen.AddProject.route) { ProjectForm(navController) }
        recordScreen(Screen.EditProject) { ProjectForm(navController) }
        recordScreen(Screen.CraftCard) { CraftCardScreen(onClose = goBack) }
        recordScreen(Screen.Timer) {
            TimerScreen(
                onNavigateToProjects = goBack,
                onNavigateToPatternEditor = { navController.navigate(Screen.PatternEditor.of(it)) },
                onNavigateToCard = { navController.navigate(Screen.CraftCard.of(it)) }
            )
        }
        recordScreen(Screen.Stats) { StatsScreen(onNavigateBack = goBack) }
        composable(Screen.Settings.route) { SettingsScreen(onNavigateBack = goBack) }
        composable(Screen.PatternEditorNew.route) { PatternEditorScreen(onNavigateBack = goBack) }
        recordScreen(Screen.PatternEditor) { PatternEditorScreen(onNavigateBack = goBack) }
    }
}

private fun NavGraphBuilder.recordScreen(screen: Screen.OfRecord, content: @Composable () -> Unit) {
    composable(
        route = screen.route,
        arguments = listOf(navArgument(screen.argument) { type = NavType.LongType })
    ) { content() }
}

/** Форма проекта. Новый проект ведёт к счётчику; карточка открывается поверх, чтобы закрыть её и сразу считать. */
@Composable
private fun ProjectForm(navController: NavController) {
    AddProjectScreen(
        onNavigateBack = { navController.popBackStack() },
        onProjectCreated = { projectId, fillCard ->
            navController.navigate(Screen.Timer.of(projectId)) { popUpTo(Screen.ProjectsList.route) }
            if (fillCard) navController.navigate(Screen.CraftCard.of(projectId))
        }
    )
}

private fun ProjectsDestination.route(): String = when (this) {
    ProjectsDestination.NewProject -> Screen.AddProject.route
    ProjectsDestination.Patterns -> Screen.PatternEditorNew.route
    ProjectsDestination.Settings -> Screen.Settings.route
    is ProjectsDestination.Counter -> Screen.Timer.of(projectId)
    is ProjectsDestination.Stats -> Screen.Stats.of(projectId)
    is ProjectsDestination.Card -> Screen.CraftCard.of(projectId)
    is ProjectsDestination.EditProject -> Screen.EditProject.of(projectId)
    is ProjectsDestination.PatternEditor -> Screen.PatternEditor.of(patternId)
}
