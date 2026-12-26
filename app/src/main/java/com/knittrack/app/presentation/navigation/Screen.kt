package com.knittrack.app.presentation.navigation

/** Маршруты навигации. */
sealed class Screen(val route: String) {
    /** Список проектов. */
    object ProjectsList : Screen("projects_list")
    /** Создание проекта. */
    object AddProject : Screen("add_project")
    /** Правка проекта. */
    object EditProject : Screen("edit_project")
    /** Карточка вещи. */
    object CraftCard : Screen("craft_card")
    /** Таймер вязания. */
    object Timer : Screen("timer")
    /** Статистика. */
    object Stats : Screen("stats")
    /** Настройки. */
    object Settings : Screen("settings")
    /** Редактор схемы. */
    object PatternEditor : Screen("pattern_editor")
    /** Редактор новой схемы. */
    object PatternEditorNew : Screen("pattern_editor_new")
}
