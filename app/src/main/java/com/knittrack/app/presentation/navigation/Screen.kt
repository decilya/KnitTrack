package com.knittrack.app.presentation.navigation

/** Аргумент маршрута: id проекта. */
const val PROJECT_ID_ARG = "projectId"

/** Аргумент маршрута: id схемы. */
const val PATTERN_ID_ARG = "patternId"

/** Маршруты навигации. */
sealed class Screen(val route: String) {

    /** Экран одной записи; её id передаётся в аргументе [argument]. */
    sealed class OfRecord(private val path: String, val argument: String) : Screen("$path/{$argument}") {
        /** Маршрут к записи [id]. */
        fun of(id: Long): String = "$path/$id"
    }

    /** Список проектов. */
    data object ProjectsList : Screen("projects_list")

    /** Создание проекта. */
    data object AddProject : Screen("add_project")

    /** Правка проекта. */
    data object EditProject : OfRecord("edit_project", PROJECT_ID_ARG)

    /** Карточка вещи. */
    data object CraftCard : OfRecord("craft_card", PROJECT_ID_ARG)

    /** Таймер вязания. */
    data object Timer : OfRecord("timer", PROJECT_ID_ARG)

    /** Статистика. */
    data object Stats : OfRecord("stats", PROJECT_ID_ARG)

    /** Настройки. */
    data object Settings : Screen("settings")

    /** Редактор схемы. */
    data object PatternEditor : OfRecord("pattern_editor", PATTERN_ID_ARG)

    /** Список схем и создание новой. */
    data object PatternEditorNew : Screen("pattern_editor_new")
}
